from reportlab.lib import colors
from reportlab.lib.enums import TA_CENTER, TA_LEFT
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import getSampleStyleSheet, ParagraphStyle
from reportlab.lib.units import mm
from reportlab.platypus import BaseDocTemplate, Frame, PageTemplate, Paragraph, Spacer, Table, TableStyle, PageBreak, KeepTogether
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.pdfbase import pdfmetrics
from reportlab.lib.colors import HexColor
from pathlib import Path

OUT = Path('/Users/shahilkhan/Desktop/TREE copy/output/pdf/nova-project-status-and-cloud-migration.pdf')
OUT.parent.mkdir(parents=True, exist_ok=True)
PAGE_W, PAGE_H = A4

INK = HexColor('#17232E')
MUTED = HexColor('#586873')
TEAL = HexColor('#087F82')
PALE = HexColor('#EAF6F5')
LINE = HexColor('#D9E2E4')
PINK = HexColor('#C12B68')
GOLD = HexColor('#F2B85A')

styles = getSampleStyleSheet()
styles.add(ParagraphStyle(name='CoverTitle', parent=styles['Title'], fontName='Helvetica-Bold', fontSize=27, leading=32, textColor=INK, alignment=TA_LEFT, spaceAfter=10))
styles.add(ParagraphStyle(name='CoverSub', parent=styles['Normal'], fontName='Helvetica', fontSize=11, leading=17, textColor=MUTED, spaceAfter=9))
styles.add(ParagraphStyle(name='H1x', parent=styles['Heading1'], fontName='Helvetica-Bold', fontSize=17, leading=21, textColor=INK, spaceBefore=5, spaceAfter=9, keepWithNext=True))
styles.add(ParagraphStyle(name='H2x', parent=styles['Heading2'], fontName='Helvetica-Bold', fontSize=11, leading=14, textColor=TEAL, spaceBefore=8, spaceAfter=4, keepWithNext=True))
styles.add(ParagraphStyle(name='Bodyx', parent=styles['BodyText'], fontName='Helvetica', fontSize=8.8, leading=12.2, textColor=INK, spaceAfter=5))
styles.add(ParagraphStyle(name='Smallx', parent=styles['BodyText'], fontName='Helvetica', fontSize=7.3, leading=9.7, textColor=MUTED, spaceAfter=2))
styles.add(ParagraphStyle(name='Cell', parent=styles['BodyText'], fontName='Helvetica', fontSize=7.3, leading=9.5, textColor=INK))
styles.add(ParagraphStyle(name='CellBold', parent=styles['BodyText'], fontName='Helvetica-Bold', fontSize=7.5, leading=9.7, textColor=INK))
styles.add(ParagraphStyle(name='WhiteHead', parent=styles['BodyText'], fontName='Helvetica-Bold', fontSize=7.5, leading=9, textColor=colors.white))
styles.add(ParagraphStyle(name='Callout', parent=styles['BodyText'], fontName='Helvetica-Bold', fontSize=9, leading=13, textColor=TEAL))
styles.add(ParagraphStyle(name='Step', parent=styles['BodyText'], fontName='Helvetica', fontSize=8.3, leading=11.5, textColor=INK, leftIndent=10, firstLineIndent=-10, spaceAfter=4))

class ReportDoc(BaseDocTemplate):
    def __init__(self, filename):
        super().__init__(filename, pagesize=A4, leftMargin=17*mm, rightMargin=17*mm, topMargin=19*mm, bottomMargin=18*mm, title='NOVA Project Status and Cloud Migration Report', author='NOVA project report')
        frame = Frame(self.leftMargin, self.bottomMargin, self.width, self.height, id='normal', leftPadding=0, rightPadding=0, topPadding=2, bottomPadding=2)
        self.addPageTemplates([PageTemplate(id='main', frames=[frame], onPage=self.paint_page)])
    def paint_page(self, canvas, doc):
        canvas.saveState()
        if doc.page > 1:
            canvas.setStrokeColor(LINE)
            canvas.setLineWidth(0.6)
            canvas.line(17*mm, PAGE_H-13*mm, PAGE_W-17*mm, PAGE_H-13*mm)
            canvas.setFont('Helvetica-Bold', 7.5)
            canvas.setFillColor(TEAL)
            canvas.drawString(17*mm, PAGE_H-10*mm, 'NOVA  /  PROJECT STATUS')
        canvas.setStrokeColor(LINE)
        canvas.line(17*mm, 12*mm, PAGE_W-17*mm, 12*mm)
        canvas.setFont('Helvetica', 7)
        canvas.setFillColor(MUTED)
        canvas.drawString(17*mm, 8*mm, 'Prepared 05 Dec 2026  |  Internal project handoff')
        canvas.drawRightString(PAGE_W-17*mm, 8*mm, f'{doc.page}')
        canvas.restoreState()

def P(text, style='Bodyx'):
    return Paragraph(text, styles[style])

def make_table(rows, widths, header=True, font_size=7.3):
    converted=[]
    for ri, row in enumerate(rows):
        converted.append([c if isinstance(c, Paragraph) else P(str(c), 'WhiteHead' if header and ri == 0 else ('CellBold' if ri > 0 and c == row[0] else 'Cell')) for c in row])
    t=Table(converted, colWidths=widths, repeatRows=1 if header else 0, hAlign='LEFT')
    commands=[('VALIGN',(0,0),(-1,-1),'TOP'),('GRID',(0,0),(-1,-1),0.35,LINE),('LEFTPADDING',(0,0),(-1,-1),6),('RIGHTPADDING',(0,0),(-1,-1),6),('TOPPADDING',(0,0),(-1,-1),5),('BOTTOMPADDING',(0,0),(-1,-1),5)]
    if header:
        commands += [('BACKGROUND',(0,0),(-1,0),INK),('TEXTCOLOR',(0,0),(-1,0),colors.white)]
    for ri in range(1 if header else 0, len(rows)):
        if ri % 2 == (1 if header else 0): commands.append(('BACKGROUND',(0,ri),(-1,ri),HexColor('#F6F9F9')))
    t.setStyle(TableStyle(commands))
    return t

story=[]
story += [Spacer(1,10*mm), P('NOVA', 'H2x'), P('Project status &amp;<br/>cloud migration map', 'CoverTitle'), P('A plain-language handoff: what is in the project, what connects to what, what has been verified, and what is still waiting for cloud setup.', 'CoverSub'), Spacer(1,4*mm)]
cover = Table([[P('<b>PROJECT</b><br/>AI-assisted beauty and shopping MVP', 'Cell'), P('<b>CHECKOUT</b><br/>/Users/shahilkhan/Desktop/TREE copy', 'Cell')], [P('<b>STATUS</b><br/>Local-first application; cloud integrations prepared but not connected', 'Cell'), P('<b>REPORT DATE</b><br/>05 December 2026', 'Cell')]], colWidths=[87*mm,87*mm])
cover.setStyle(TableStyle([('BACKGROUND',(0,0),(-1,-1),PALE),('BOX',(0,0),(-1,-1),0.7,LINE),('INNERGRID',(0,0),(-1,-1),0.45,LINE),('VALIGN',(0,0),(-1,-1),'TOP'),('LEFTPADDING',(0,0),(-1,-1),9),('RIGHTPADDING',(0,0),(-1,-1),9),('TOPPADDING',(0,0),(-1,-1),9),('BOTTOMPADDING',(0,0),(-1,-1),9)]))
story += [cover, Spacer(1,7*mm), P('At a glance', 'H1x'), P('NOVA is an Angular storefront, Spring Boot API, PostgreSQL database, and small FastAPI advisor service. The backend owns commerce records. Cloud integrations are optional and gated. New migration, media, and staged Beauty import code was exercised against an isolated local database restore; no Supabase, R2, or Upstash connection, restore, upload, or cutover has been performed.', 'Bodyx')]
story += [P('Current verified state', 'H2x'), make_table([
    ['Area','Current state'],
    ['Local database','Source database remains at Flyway V28. A verified backup was restored in isolation; Flyway V29/V30 validated and applied, and Hibernate JPA initialization passed.'],
    ['Backend check','Maven test lifecycle passed; the project has no Java test sources. Spring Boot served health, Beauty campaign and search suggestions on a temporary local port; each returned HTTP 200.'],
    ['Frontend check','Strict Angular TypeScript compilation passed. Angular production/development bundle builds still terminate with SIGABRT after “Building...” and have no fresh build output.'],
    ['Cloud services','No remote connection attempted. Supabase JDBC URL and username are still awaited. R2 values are expected in ignored .env but were not read or checked. Upstash remains untested.'],
], [36*mm,138*mm]), Spacer(1,4*mm), P('Important: this report does not include any password, API key, token, or private endpoint value.', 'Smallx'), PageBreak()]

story += [P('1. What the project contains', 'H1x'), P('The current checkout is a feature-rich demo commerce MVP. Product names, prices, ratings, and stock are demo content unless an administrator enters sourced data. The order flow records orders but does not charge a payment method.', 'Bodyx')]
story += [make_table([
 ['Module','What it does'],
 ['Storefront and catalogue','Browse/search/filter/sort/paginate products, categories and brands; open product details; save and compare products.'],
 ['Accounts and profile','Register/sign in, BCrypt password hashes, signed access tokens, refresh-token rotation/revocation, profile editing and address book. New registrations are CUSTOMER accounts.'],
 ['Cart and orders','Guest cart can be migrated on sign-in; account cart, order history, cancellation and printable receipt are supported. Order amounts use server-side snapshots; no payment, tax or shipping charge is processed.'],
 ['Reviews and prices','Purchase-linked reviews go to moderation; customers can vote/report. Admins moderate. Price alerts rely on administrator-entered, sourced observations; there is no automatic price-feed polling.'],
 ['Budgets, groups and rewards','Budget plans and product suggestions, private shopping groups, notifications, comparison shares, referral records and demo reward points.'],
 ['Administration','Product/category/brand editing, stock/listing actions, account status/role review, review/report moderation, price observation entry and no-payment order status handling.'],
 ['Beauty and media','Approved campaign and brand assets can be served from media records. Admin upload/review APIs support public assets, but a complete UI for every new workflow is not yet present. Staged Beauty product proposals require price and stock confirmation before live creation; external images are not downloaded automatically.'],
], [43*mm,131*mm]), Spacer(1,3*mm), P('Blueprint areas not present as working modules include payment processing, warehouse/supplier procurement, delivery/serviceability, CMS promotion APIs, audit logs, analytics, visual search and automated price polling.', 'Smallx'), PageBreak()]

story += [P('2. What connects to what', 'H1x'), P('The arrows below show the current service boundaries. Optional services are called only when configured and enabled.', 'Bodyx')]
story += [make_table([
 ['From','Connects to','Purpose / source of truth'],
 ['Angular 21 storefront','Spring Boot REST API at /api/v1','Storefront, account, catalogue, cart, order and admin actions. The browser never gets database or storage credentials.'],
['Spring Boot 4.2 modular monolith','PostgreSQL 16 + Flyway','Authoritative records for users, products, prices, carts, orders, reviews and other signed-in data. Flyway V1-V28 remains historical; V29/V30 add media and Beauty import staging.'],
 ['Spring Boot','FastAPI advisor','Internal, minimized requests for grounded suggestions/support. Spring selects data; FastAPI does not write commerce records.'],
 ['FastAPI','OpenAI Responses API (optional)','Only when a server-side key is configured. Deterministic local fallback is used when unavailable.'],
 ['Spring Boot image service','Cloudinary default; R2 optional','R2 adapter supports public/private buckets, signed private downloads, registered media, campaign serving and moderation. R2 is not configured or tested.'],
 ['Spring Boot','Redis / Upstash optional','Opt-in cache for products, categories, brands, search, home/Beauty campaigns and admin summaries; price, stock and catalogue writes evict related entries. Shared rate counters use a local fallback.'],
 ['Spring Boot','SMTP optional','Email verification and password reset. SMTP is not configured in this checkout.'],
 ['Browser local storage','No server','Guest cart, guest saved products and comparison shortlist remain local to that browser/device.'],
], [35*mm,46*mm,93*mm]), Spacer(1,5*mm), P('Simplified map', 'H2x'), P('<b>Angular</b> -&gt; <b>Spring Boot</b> -&gt; <b>PostgreSQL</b><br/><b>Spring Boot</b> -&gt; FastAPI -&gt; OpenAI (optional)<br/><b>Spring Boot</b> -&gt; Cloudinary (default) or R2 public/private buckets (optional)<br/><b>Spring Boot</b> -&gt; Redis (optional) and SMTP (optional)<br/><b>Beauty admin staging</b> -&gt; review -&gt; approved campaign or confirmed catalogue proposal', 'Callout'), PageBreak()]

story += [P('3. Cloud migration work and safety gates', 'H1x'), P('The codebase now has optional infrastructure wiring without changing the SQL schema or replacing the current authentication and business logic.', 'Bodyx')]
story += [make_table([
 ['Service','Prepared change','Still needed'],
 ['Supabase PostgreSQL','DB_URL / DB_USERNAME / DB_PASSWORD aliases; cloud-mode and TLS checks; separate approval flags guard cloud startup and Flyway. V29/V30 add media assets and Beauty import staging.','Full PostgreSQL JDBC URL and database role name. Then read-only comparison/dry run. Restore and primary switch need separate approval.'],
 ['Cloudflare R2','Optional public/private object storage; image validation, content-addressed keys, signed private downloads, provenance/moderation and post-commit cleanup checks. Cloudinary remains default.','Account ID, access key ID, secret, endpoint and public base URL/custom domain. User plans to place values in ignored .env; no check has been made.'],
 ['Upstash Redis','Opt-in cache for catalogue, search, home/Beauty campaigns and admin summaries; separate shared rate-limit counters; local fallback retained.','Values supplied in conversation are not persisted or tested. Add them only to private runtime configuration before a connectivity check.'],
], [31*mm,75*mm,68*mm]), Spacer(1,4*mm), P('Migration is deliberately not automatic. The target schema must be inspected first, then the backup restored only after review and approval. Cloud mode is guarded in both the launcher and Spring startup. No destructive restore or primary switch has occurred.', 'Bodyx'), P('Data and media backup', 'H2x'), P('Verified backup location: <font name="Courier">/private/tmp/NOVA-cloud-migration-backup-20261205T003421+0530</font>. It contains a custom database dump, schema-only SQL, Flyway history, public row counts, restore TOC, and a local frontend-media archive with SHA-256 manifest. The dump restored successfully into an isolated verification database; all 36 public table names and row counts matched. Ten backup artifact checksums now verify. The temporary verification database was dropped and the source database was not modified.', 'Bodyx'), P('This backup currently lives under temporary storage. Copy it to a durable, access-controlled location before relying on it across machine restarts or cleanup.', 'Smallx'), PageBreak()]

story += [P('4. Build, verification and current limits', 'H1x'), make_table([
 ['Check','Result'],
 ['Maven test/build','PASS - Maven test lifecycle completed; no Java test sources exist, so Surefire reported “No tests to run.”'],
 ['Shell syntax','PASS - launcher and backup/restore/media-transfer scripts passed bash -n.'],
 ['Python utilities','PASS - manifest and database dry-run scripts passed py_compile; plan-only database command made no connection.'],
 ['Media inventory','PASS - 52 local frontend assets, 13,563,601 bytes; manifest generated. No external campaign images were copied.'],
 ['Backup restore','PASS - isolated restore and exact table/count comparison; temporary database removed. Ten checksum entries verified.'],
 ['Angular checks','STRICT TYPE CHECK PASS. Production/development bundle builds remain NOT VERIFIED: Node SIGABRT (exit 134) after “Building...” without diagnostic; existing frontend/dist output was unchanged.'],
 ['Local Spring/API','PASS - Flyway 30 validated and JPA initialized. Health, Beauty campaign and product suggestions returned HTTP 200 on port 18317 against temporary local data.'],
 ['Cloud integration','NOT TESTED - no Supabase, R2 or Upstash connection was made.'],
], [39*mm,135*mm]), Spacer(1,4*mm), P('This report is not a claim that the whole production website has passed end-to-end verification. A fresh Angular bundle and browser review remain outstanding. The temporary app/database used for this check are not left running.', 'Bodyx'), P('Local run and administrator access', 'H2x'), P('The repo provides <font name="Courier">./run-local.sh</font> to start the local PostgreSQL, Spring API, FastAPI advisor and Angular preview. The default admin page is <font name="Courier">http://localhost:4201/admin</font> when that preview port is selected. There are no default admin credentials: register a normal account, grant the ADMIN role using the documented local-only SQL bootstrap, then sign out and sign in again. Public sign-up does not create administrators.', 'Bodyx'), P('5. Next required inputs and steps', 'H1x'), P('For a read-only Supabase connection check, send the full PostgreSQL JDBC URL and database role/username. The password and publishable key are not repeated here; a publishable key is not used for Spring JDBC.', 'Step'), P('You said you will add R2 account ID, access key ID, secret access key, endpoint, and public base URL/custom domain to ignored .env. I have not opened or inspected that file. Bucket defaults are quickcommerce-public and quickcommerce-private.', 'Step'), P('Upstash connection values were shared in chat. They remain untested and should be supplied through private runtime configuration before a connectivity check.', 'Step'), P('After configuration, review a read-only database comparison first. A restore, bulk R2 upload, or primary database switch must be approved separately before that action.', 'Step'), Spacer(1,4*mm), P('Project references', 'H2x'), P('README.md; docs/architecture.md; docs/phase-status.md; docs/local-admin.md; docs/CLOUD_SETUP.md; docs/DATABASE_MIGRATION.md; docs/BACKUP_AND_RESTORE.md; docs/MEDIA_MIGRATION.md; docs/REDIS_SETUP.md; docs/TESTING_REPORT.md.', 'Smallx')]

ReportDoc(str(OUT)).build(story)
print(OUT)
