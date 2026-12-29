package com.nova.integration;

import com.nova.auth.dto.LoginRequest;
import com.nova.auth.dto.RegisterRequest;
import com.nova.auth.repository.RoleRepository;
import com.nova.auth.repository.UserAccountRepository;
import com.nova.auth.service.AuthService;
import com.nova.support.IsolatedDatabaseSupport;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("cloud")
@EnabledIfEnvironmentVariable(named="NOVA_ISOLATED_TEST_DATABASE",matches="true")
class StorefrontManagementIntegrationTest extends IsolatedDatabaseSupport {
    @Autowired MockMvc mvc;
    @Autowired AuthService auth;
    @Autowired UserAccountRepository users;
    @Autowired RoleRepository roles;
    @Autowired JdbcTemplate jdbc;

    String token(boolean admin) {
        String email=UUID.randomUUID()+"@example.test", password="Isolated-Test-Password-492!";
        auth.register(new RegisterRequest(email,password,"Storefront test",null));
        var user=users.findByEmailIgnoreCase(email).orElseThrow();
        if(admin){user.getRoles().add(roles.findByName("ADMIN").orElseThrow());users.save(user);}
        return auth.login(new LoginRequest(email,password),"127.0.0.1").accessToken();
    }
    String call(MockHttpServletRequestBuilder req,String token,int code,String body) throws Exception {
        if(token!=null) req.header("Authorization","Bearer "+token);
        if(body!=null) req.contentType(APPLICATION_JSON).content(body);
        return mvc.perform(req).andExpect(status().is(code)).andReturn().getResponse().getContentAsString();
    }
    long id(String json){return ((Number)JsonPath.read(json,"$.id")).longValue();}
    boolean hasId(String json,long id) {
        java.util.List<Number> ids=JsonPath.read(json,"$.content[*].id");
        return ids.stream().anyMatch(n->n.longValue()==id);
    }
    String placement(String status,boolean home,boolean category,boolean brand,String sections) {
        return """
            {"publicationStatus":"%s","showOnHomepage":%s,"showOnCategory":%s,"showOnBrand":%s,
             "displayPriority":1,"sectionIds":%s}
            """.formatted(status,home,category,brand,sections);
    }
    @Test void publicationPlacementAndVisibilityAreEnforced() throws Exception {
        String admin=token(true), customer=token(false), suffix=UUID.randomUUID().toString();
        String category=jdbc.queryForObject("select slug from categories where active order by id limit 1",String.class);
        String brand=jdbc.queryForObject("select name from brands where active order by id limit 1",String.class);
        String slug="placement-"+suffix;
        String product="""
            {"slug":"%s","name":"Placement test","brand":"%s","categorySlug":"%s",
             "description":"Isolated listing","price":50,"currency":"INR","stockQuantity":5,
             "imageTone":"green","priceSource":"Isolated test"}
            """.formatted(slug,brand,category);
        call(get("/api/v1/admin/homepage/sections"),customer,403,null);
        call(post("/api/v1/admin/homepage/sections"),null,401,"{}");
        long productId=id(call(post("/api/v1/admin/products"),admin,201,product));
        call(get("/api/v1/products/"+slug),null,404,null);
        String section="""
            {"title":"Test collection","slug":"test-%s","description":"Test","sectionType":"CUSTOM_COLLECTION",
             "selectionMode":"MANUAL","displayOrder":1,"active":true,"maxProducts":12,"layoutType":"GRID","configuration":{}}
            """.formatted(suffix);
        long sectionId=id(call(post("/api/v1/admin/homepage/sections"),admin,201,section));
        String featured=jdbc.queryForObject("select id::text from homepage_sections where slug='featured-products'",String.class);
        String put=placement("PUBLISHED",true,true,true,"["+sectionId+","+featured+"]");
        call(put("/api/v1/admin/products/"+productId+"/placements"),admin,200,put);
        call(get("/api/v1/products/"+slug),null,200,null);
        call(get("/api/v1/storefront/homepage"),null,200,null);
        String collection=call(get("/api/v1/storefront/sections/test-"+suffix+"/products"),null,200,null);
        assertEquals(productId,((Number)JsonPath.read(collection,"$.products[0].id")).longValue());
        assertEquals(2,jdbc.queryForObject("select count(*) from product_placements where product_id=?",Integer.class,productId));
        call(put("/api/v1/admin/products/"+productId+"/placements"),admin,400,
            placement("PUBLISHED",true,true,true,"["+sectionId+","+sectionId+"]"));
        call(put("/api/v1/admin/products/"+productId+"/placements"),admin,200,
            placement("PUBLISHED",false,true,true,"["+sectionId+","+featured+"]"));
        collection=call(get("/api/v1/storefront/sections/test-"+suffix+"/products"),null,200,null);
        assertTrue(((java.util.List<?>)JsonPath.read(collection,"$.products")).isEmpty());
        String byCategory=call(get("/api/v1/products").param("category",category).param("size","48"),null,200,null);
        assertTrue(hasId(byCategory,productId));
        call(put("/api/v1/admin/products/"+productId+"/placements"),admin,200,
            placement("PUBLISHED",true,false,false,"["+sectionId+"]"));
        byCategory=call(get("/api/v1/products").param("category",category).param("size","48"),null,200,null);
        assertFalse(hasId(byCategory,productId));
        String byBrand=call(get("/api/v1/products").param("brand",brand).param("size","48"),null,200,null);
        assertFalse(hasId(byBrand,productId));
        call(post("/api/v1/storefront/products/"+productId+"/view"),null,204,
            "{\"sessionId\":\""+UUID.randomUUID()+"\"}");
        call(put("/api/v1/admin/products/"+productId+"/placements"),admin,200,
            placement("ARCHIVED",true,true,true,"[]"));
        call(get("/api/v1/products/"+slug),null,404,null);
        call(delete("/api/v1/admin/homepage/sections/"+sectionId),admin,204,null);
    }
    @Test void sectionsCanBeHiddenReorderedAndPreviewed() throws Exception {
        String admin=token(true);
        String slug="collection-"+UUID.randomUUID();
        String body="""
            {"title":"Collection","slug":"%s","description":"Test","sectionType":"CUSTOM_COLLECTION",
             "selectionMode":"CATEGORY","displayOrder":1,"active":false,"maxProducts":5,"layoutType":"CAROUSEL",
             "configuration":{"targetSlug":"%s"}}
            """.formatted(slug,jdbc.queryForObject("select slug from categories where active and show_on_storefront order by id limit 1",String.class));
        long id=id(call(post("/api/v1/admin/homepage/sections"),admin,201,body));
        call(get("/api/v1/storefront/sections/"+slug+"/products"),null,404,null);
        call(post("/api/v1/admin/homepage/sections/preview"),admin,200,
            "{\"sectionId\":"+id+",\"section\":"+body+"}");
        var ids=jdbc.queryForList("select id from homepage_sections order by id",Long.class);
        java.util.Collections.reverse(ids);
        call(patch("/api/v1/admin/homepage/sections/reorder"),admin,204,ids.toString());
        assertEquals(ids.get(0),jdbc.queryForObject("select id from homepage_sections order by display_order,id limit 1",Long.class));
        call(delete("/api/v1/admin/homepage/sections/"+id),admin,204,null);
    }
    @Test void automaticSectionsRespectDatesOffersAndVisibility() throws Exception {
        String admin=token(true), suffix=UUID.randomUUID().toString(), brand="Brand "+suffix, category="category-"+suffix;
        long brandId=id(call(post("/api/v1/admin/brands"),admin,201,
            "{\"slug\":\"brand-"+suffix+"\",\"name\":\""+brand+"\"}"));
        call(post("/api/v1/admin/categories"),admin,201,
            "{\"slug\":\""+category+"\",\"name\":\"Test category\"}");
        String slug="offer-"+suffix;
        String body="""
            {"slug":"%s","name":"Offer test","brand":"%s","categorySlug":"%s",
             "description":"Isolated test","price":100,"currency":"INR","stockQuantity":3,
             "imageTone":"green","priceSource":"Isolated test"}
            """.formatted(slug,brand,category);
        long product=id(call(post("/api/v1/admin/products"),admin,201,body));
        String now=java.time.Instant.now().minusSeconds(60).toString();
        String end=java.time.Instant.now().plusSeconds(3600).toString();
        String placement="""
            {"publicationStatus":"PUBLISHED","showOnHomepage":true,"showOnCategory":true,"showOnBrand":true,
             "displayPriority":0,"sectionIds":[],"offerPrice":75,"offerStartAt":"%s","offerEndAt":"%s","offerSource":"Isolated test"}
            """.formatted(now,end);
        call(put("/api/v1/admin/products/"+product+"/placements"),admin,200,placement);
        mvc.perform(get("/api/v1/products/"+slug)).andExpect(status().isOk()).andExpect(jsonPath("$.price").value(75));
        String offers=call(get("/api/v1/storefront/sections/special-offers/products"),null,200,null);
        assertTrue(((java.util.List<?>)JsonPath.read(offers,"$.products[*].name")).contains("Offer test"));
        jdbc.update("update products set published_at=now()-interval '10 days' where id=?",product);
        String arrivals=call(get("/api/v1/storefront/sections/new-arrivals/products"),null,200,null);
        assertFalse(((java.util.List<?>)JsonPath.read(arrivals,"$.products[*].name")).contains("Offer test"));
        call(patch("/api/v1/admin/products/"+product+"/visibility"),admin,200,"{\"showOnBrand\":false}");
        String brands=call(get("/api/v1/brands").param("category",category),null,200,null);
        assertTrue(((java.util.List<?>)JsonPath.read(brands,"$[*].id")).isEmpty());
        String byCategory=call(get("/api/v1/products").param("category",category),null,200,null);
        assertTrue(hasId(byCategory,product));
        call(patch("/api/v1/admin/storefront/brands/"+brandId),admin,204,"{\"visible\":false}");
        String allBrands=call(get("/api/v1/brands"),null,200,null);
        java.util.List<Number> ids=JsonPath.read(allBrands,"$[*].id");
        assertFalse(ids.stream().anyMatch(n->n.longValue()==brandId));
    }

}
