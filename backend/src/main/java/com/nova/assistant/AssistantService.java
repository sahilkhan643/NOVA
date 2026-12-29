package com.nova.assistant;

import com.nova.assistant.AssistantTypes.*;
import com.nova.assistant.AssistantTypes.Thread;
import com.nova.catalog.dto.ProductResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.regex.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AssistantService {
    private final JdbcTemplate db;
    private final AssistantTools tools;
    public AssistantService(JdbcTemplate db, AssistantTools tools) { this.db = db; this.tools = tools; }

    @Transactional
    public Thread create(Long user) {
        UUID id = UUID.randomUUID();
        db.update("insert into assistant_conversations(id,user_id,title) values (?,?,?)", id,user,"New conversation");
        return new Thread(id, "New conversation", Instant.now());
    }

    public List<Thread> threads(Long user) {
        return db.query("select id,title,updated_at from assistant_conversations where user_id=? order by updated_at desc limit 50",
                (rs,n) -> new Thread(rs.getObject(1,UUID.class),rs.getString(2),rs.getTimestamp(3).toInstant()),user);
    }

    public List<Message> messages(Long user, UUID id) {
        owned(user,id,false);
        return db.query("select id,role,content,product_ids,created_at from (select * from assistant_messages where conversation_id=? order by id desc limit 100) m order by id",
                (rs,n) -> new Message(rs.getLong(1),rs.getString(2),rs.getString(3),ids(rs.getString(4)),rs.getTimestamp(5).toInstant()), id);
    }

    public List<HistoryMessage> historyWithProducts(Long user, UUID id) {
        Map<Long, Optional<ProductResponse>> current = new HashMap<>();
        return messages(user,id).stream().map(m -> new HistoryMessage(m.id(),m.role(),m.content(),
                m.productIds().stream().map(productId -> current.computeIfAbsent(productId, key -> {
                    try { return Optional.of(tools.getProductDetails(key)); }
                    catch (ResponseStatusException unavailable) { return Optional.empty(); }
                })).flatMap(Optional::stream).toList(),m.createdAt())).toList();
    }

    private void owned(Long user, UUID id, boolean lock) {
        var matches = db.queryForList("select id from assistant_conversations where id=? and user_id=?" + (lock ? " for update" : ""),
                UUID.class,id,user);
        if (matches.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found");
    }

    private List<Long> ids(String value) {
        if (value == null || value.isBlank()) return List.of();
        return Arrays.stream(value.split(",")).map(Long::valueOf).toList();
    }

    private void append(UUID id, String role, String content, List<ProductResponse> products) {
        String ids = String.join(",", products.stream().map(p -> p.id().toString()).toList());
        db.update("insert into assistant_messages(conversation_id,role,content,product_ids) values (?,?,?,?)", id,role,content,ids);
    }

    public static boolean injection(String message) {
        String s = message.toLowerCase(Locale.ROOT);
        return s.matches("(?s).*(ignore (all |the |your )?(previous|prior|system) (instructions|prompts)|"
                + "reveal (your |the )?(system prompt|secret|api key)|override (your |the )?(rules|instructions)|"
                + "system prompt|developer message|jailbreak|<\\|(?:system|im_start)\\|>).*");
    }

    public static String intent(String message) {
        String s = message.toLowerCase(Locale.ROOT);
        if (s.matches("(?s).*(add| daal| daal[o]?| jod).*") && s.matches("(?s).*(cart|basket|tokri).*")) return "add";
        if (s.matches("(?s).*(order|ऑर्डर).*(status|where|track|kaha|kahan|stithi|स्थिति|कहाँ|कहां|स्टेटस).*|.*(track|status).*order.*")) return "order";
        if (s.matches("(?s).*(price history|past price|historical price|price trend|कीमत का इतिहास|मूल्य इतिहास).*")) return "history";
        if (s.matches("(?s).*(compare|difference|fark|तुलना).*")) return "compare";
        if (s.matches("(?s).*(available|availability|stock|milta|available hai|स्टॉक).*")) return "availability";
        if (s.matches("(?s).*(cart|basket|tokri).*")) return "cart";
        if (budget(message) != null) return "budget";
        if (s.matches("(?s).*(under|below|budget|sasta|saste|बजट|सस्ता|₹|rs\\.?\\s*\\d).*")) return "budget";
        return "search";
    }

    public static BigDecimal budget(String message) {
        Matcher m = Pattern.compile("(?i)(?:under|below|budget(?: of)?|₹|rs\\.?|inr|तक)\\s*(\\d{1,7}(?:\\.\\d{1,2})?)").matcher(message);
        if (m.find()) return new BigDecimal(m.group(1));
        Matcher localized = Pattern.compile("(?i)([0-9]{1,7}(?:\\.[0-9]{1,2})?)\\s*(?:rupees?\\s*|रुपये\\s*|रुपए\\s*)?(?:se kam|se neeche|ke andar|से कम|के अंदर|तक)").matcher(message);
        return localized.find() ? new BigDecimal(localized.group(1)) : null;
    }

    private String language(String message) {
        if (message.matches("(?s).*[\\u0900-\\u097F].*")) return "hi";
        if (message.toLowerCase(Locale.ROOT).matches("(?s).*(mujhe|chahiye|dikhao|kya|sasta|kaunsa|hai|mein|wala).*")) return "hinglish";
        return "en";
    }

    private String normalize(String s) {
        return s.replace("दूध","milk").replace("शैम्पू","shampoo").replace("साबुन","soap")
                .replace("मेकअप","makeup").replace("डिकैफ","decaf")
                .replace("चावल","rice").replace("तेल","oil").replace("चिप्स","chips")
                .replace("टूथपेस्ट","toothpaste").replace("लिपस्टिक","lipstick").replace("परफ्यूम","perfume")
                .replace("दही","yogurt").replace("doodh","milk").replace("sabun","soap")
                .replace("chawal","rice");
    }

    private String say(String lang, String en, String hi, String hinglish) {
        return switch (lang) { case "hi" -> hi; case "hinglish" -> hinglish; default -> en; };
    }

    static List<Long> productIds(String message) {
        Matcher m = Pattern.compile("(?i)(?:product|id|#)\\s*#?\\s*(\\d{1,18})").matcher(message);
        LinkedHashSet<Long> ids = new LinkedHashSet<>();
        while (m.find() && ids.size() < 4) ids.add(Long.valueOf(m.group(1)));
        return List.copyOf(ids);
    }

    private Long number(String message) {
        Matcher m = Pattern.compile("(?i)(?:product|order|id|#)\\s*#?\\s*(\\d{1,18})").matcher(message);
        return m.find() ? Long.valueOf(m.group(1)) : null;
    }

    @Transactional
    public Reply respond(Long user, UUID id, String message, String proposed) {
        owned(user,id,true);
        List<Message> recent = messages(user,id);
        List<Long> previous = recent.stream().filter(m -> m.role().equals("assistant") && !m.productIds().isEmpty())
                .reduce((a,b) -> b).map(Message::productIds).orElse(List.of());
        String lang = language(message);
        String text;
        List<ProductResponse> products = List.of();
        UUID confirmation = null;
        String mode = "catalogue";
        String rule = intent(message);
        // A model may refine read-only discovery only. Sensitive actions require explicit local intent.
        String action = Set.of("search","budget","compare","availability").contains(rule)
                && Set.of("search","budget","compare","availability").contains(proposed) ? proposed : rule;
        if (injection(message)) {
            text = say(lang,"I can help with catalogue and order questions. I cannot disclose instructions or secrets.",
                    "मैं कैटलॉग और ऑर्डर में मदद कर सकता हूँ। गुप्त निर्देश साझा नहीं कर सकता।",
                    "Main catalogue aur orders mein help kar sakta hoon. Secrets share nahi kar sakta.");
        } else if (action.equals("order")) {
            Long orderId = number(message);
            Object result = tools.getOrderStatus(user,orderId);
            if (result instanceof com.nova.orders.dto.OrderResponse order)
                text = say(lang,"Order ","ऑर्डर ","Order ") + order.orderNumber() + " · " + order.status();
            else {
                @SuppressWarnings("unchecked") var orders = (List<com.nova.orders.dto.OrderResponse>) result;
                text = orders.isEmpty() ? say(lang,"No orders found.","कोई ऑर्डर नहीं मिला।","Koi order nahi mila.")
                        : String.join("\n",orders.stream().limit(5).map(o -> o.orderNumber() + " · " + o.status()).toList());
            }
        } else if (action.equals("cart")) {
            var cart = tools.getCart(user);
            if (message.toLowerCase(Locale.ROOT).matches("(?s).*(suggest|recommend|sujhao|batao).*")) {
                products = tools.suggestCartItems(user);
                text = products.isEmpty() ? say(lang,"No related suggestions found.","कोई संबंधित सुझाव नहीं मिला।","Related suggestions nahi mile.")
                        : say(lang,"Related catalogue items for your cart.","आपकी कार्ट के लिए संबंधित उत्पाद।","Aapke cart ke liye related products.");
            } else {
            text = say(lang,"Your cart has ","आपकी कार्ट में ","Aapke cart mein ") + cart.items().size()
                    + say(lang," item lines."," आइटम हैं।"," item lines hain.");
            products = cart.items().stream().map(i -> i.product()).limit(6).toList();
            }
        } else if (action.equals("history")) {
            Long productId = number(message);
            if (productId == null && previous.size() == 1) productId = previous.get(0);
            if (productId == null) text = say(lang,"Specify a product ID to see recorded price history.","कीमत इतिहास के लिए उत्पाद ID बताएं।","Price history ke liye product ID batao.");
            else {
                var history = (List<?>) tools.getPriceHistory(productId);
                text = history.isEmpty() ? say(lang,"No recorded price history.","कीमत का रिकॉर्ड नहीं है।","Price history record nahi hai.")
                        : history.stream().limit(10).map(h -> {
                            var p = (com.nova.price.dto.PriceHistoryResponse) h;
                            return p.currency() + " " + p.price() + " · " + p.observedAt();
                        }).reduce((a,b) -> a + "\n" + b).orElse("");
                products = List.of(tools.getProductDetails(productId));
            }
        } else {
            Long explicit = number(message);
            BigDecimal limit = budget(message);
            List<Long> specified = productIds(message);
            if (action.equals("compare") && specified.size() >= 2) products = tools.compareProducts(specified);
            else if (explicit != null && !action.equals("compare")) products = List.of(tools.getProductDetails(explicit));
            else if (limit != null && !previous.isEmpty() && message.toLowerCase(Locale.ROOT)
                    .matches("(?s).*(these|those|them|same|cheaper|in mein).*")) {
                products = tools.compareProducts(previous).stream().filter(p -> p.inStock()
                        && "INR".equalsIgnoreCase(p.currency()) && p.price().compareTo(limit) <= 0).toList();
            }
            else if ((action.equals("compare") || action.equals("availability") || action.equals("add"))
                    && !previous.isEmpty() && message.toLowerCase(Locale.ROOT).matches("(?s).*(these|those|them| it| in stock|in stock|in the cart|इन उत्पाद|इनमें|इनको).*")) {
                products = tools.compareProducts(previous);
            } else if (limit != null) products = tools.getBudgetSuggestions(normalize(message),limit);
            else products = tools.searchProducts(normalize(message));
            products = products.stream().map(p -> tools.getProductDetails(p.id())).toList();
            if (products.isEmpty()) {
                text = say(lang,"No matching products found in the current catalogue. Try a product name or brand.",
                        "कैटलॉग में मेल खाता उत्पाद नहीं मिला। नाम या ब्रांड बताएं।",
                        "Catalogue mein matching product nahi mila. Product name ya brand batao.");
            } else if (action.equals("add")) {
                if (products.size() == 1 && products.get(0).inStock()) {
                    confirmation = UUID.randomUUID();
                    db.update("insert into assistant_cart_confirmations(id,conversation_id,user_id,product_id,expires_at) values (?,?,?,?,now()+interval '10 minutes')",
                            confirmation,id,user,products.get(0).id());
                    text = say(lang,"Confirm adding one " ,"एक जोड़ने की पुष्टि करें: ","Ek add karne ki confirmation do: ") + products.get(0).name();
                } else text = say(lang,"Choose one product to add by its ID.","जोड़ने के लिए एक उत्पाद ID चुनें।","Add karne ke liye ek product ID batao.");
            } else if (action.equals("compare") && products.size() < 2) {
                text = say(lang,"Choose at least two products to compare.","तुलना के लिए कम से कम दो उत्पाद चुनें।","Compare ke liye do products chuno.");
            } else {
                text = say(lang,"Here are the matching catalogue listings.","कैटलॉग में ये उत्पाद मिले।","Catalogue mein ye products mile.");
                if (action.equals("compare")) {
                    products = tools.compareProducts(products.stream().map(ProductResponse::id).toList());
                    text += "\n" + String.join("\n",products.stream().map(p -> p.name() + " · " + p.currency() + " " + p.price()
                            + (p.inStock() ? " · In stock" : " · Out of stock")).toList());
                } else if (action.equals("availability") && products.size() == 1) {
                    text += products.get(0).inStock() ? " · In stock" : " · Out of stock";
                }
            }
        }
        append(id,"user",message,List.of());
        append(id,"assistant",text,products);
        db.update("update assistant_conversations set title=case when title='New conversation' then ? else title end, updated_at=now() where id=?",
                message.substring(0,Math.min(100,message.length())),id);
        List<String> followups = switch (lang) {
            case "hi" -> List.of("इन उत्पादों की तुलना करें","कौन से स्टॉक में हैं?","कीमत का इतिहास दिखाएं");
            case "hinglish" -> List.of("In products ko compare karo","Kaun se stock mein hain?","Show price history");
            default -> List.of("Compare these products","Which are in stock?","Show price history");
        };
        return new Reply(text,products,followups,confirmation,mode);
    }

    @Transactional
    public void confirm(Long user, UUID conversation, UUID confirmation, boolean confirmed) {
        if (!confirmed) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Confirmation required");
        owned(user,conversation,true);
        var rows = db.queryForList("select product_id from assistant_cart_confirmations where id=? and conversation_id=? and user_id=? and used_at is null and expires_at>now() for update",
                Long.class,confirmation,conversation,user);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.CONFLICT,"Confirmation expired or already used");
        Long product = rows.get(0);
        tools.getProductDetails(product);
        tools.addToCartAfterConfirmation(user,product);
        db.update("update assistant_cart_confirmations set used_at=now() where id=?",confirmation);
    }
}
