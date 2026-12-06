CREATE TABLE IF NOT EXISTS shops (
 id VARCHAR(42) PRIMARY KEY, name VARCHAR(90) NOT NULL, location VARCHAR(100) NOT NULL,
 bio VARCHAR(600) NOT NULL, color VARCHAR(9) NOT NULL, active BOOLEAN NOT NULL DEFAULT TRUE, password_hash VARCHAR(255)
);
CREATE TABLE IF NOT EXISTS fruits (
 id VARCHAR(42) PRIMARY KEY, vendor_id VARCHAR(42) NOT NULL, name VARCHAR(90) NOT NULL,
 category VARCHAR(24) NOT NULL, price INT NOT NULL, unit VARCHAR(24) NOT NULL, stock INT NOT NULL, weight_grams INT NOT NULL DEFAULT 1000,
 badge VARCHAR(24) NOT NULL, photo VARCHAR(60) NOT NULL, color VARCHAR(9) NOT NULL, description VARCHAR(700) NOT NULL,
 listed BOOLEAN NOT NULL DEFAULT TRUE, position_no INT NOT NULL, FOREIGN KEY (vendor_id) REFERENCES shops(id),
 CHECK (price > 0), CHECK (stock >= 0)
);
CREATE TABLE IF NOT EXISTS site_settings (
 id INT PRIMARY KEY, name VARCHAR(40) NOT NULL, support_email VARCHAR(120) NOT NULL,
 delivery_fee INT NOT NULL, free_shipping INT NOT NULL, maintenance BOOLEAN NOT NULL,
 auto_dispatch BOOLEAN NOT NULL, preferred_courier VARCHAR(24) NOT NULL
);
CREATE TABLE IF NOT EXISTS integrations (
 code VARCHAR(24) PRIMARY KEY, name VARCHAR(60) NOT NULL, kind VARCHAR(24) NOT NULL,
 enabled BOOLEAN NOT NULL, live_mode BOOLEAN NOT NULL DEFAULT FALSE, last_result VARCHAR(180) NOT NULL DEFAULT ''
);
CREATE TABLE IF NOT EXISTS customers (
 phone VARCHAR(18) PRIMARY KEY, name VARCHAR(90) NOT NULL, address VARCHAR(400) NOT NULL, area VARCHAR(60) NOT NULL
);
CREATE TABLE IF NOT EXISTS market_orders (
 id VARCHAR(30) PRIMARY KEY, receipt_token VARCHAR(64) NOT NULL, request_key VARCHAR(64) NOT NULL UNIQUE,
 customer_name VARCHAR(90) NOT NULL, customer_email VARCHAR(120) NOT NULL DEFAULT '', phone VARCHAR(18) NOT NULL, address VARCHAR(400) NOT NULL, area VARCHAR(60) NOT NULL,
 note VARCHAR(400) NOT NULL, status VARCHAR(24) NOT NULL, payment_method VARCHAR(24) NOT NULL, payment_status VARCHAR(24) NOT NULL,
 payment_mode VARCHAR(12) NOT NULL, subtotal INT NOT NULL, delivery INT NOT NULL, total INT NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY (phone) REFERENCES customers(phone)
);
CREATE TABLE IF NOT EXISTS order_lines (
 order_id VARCHAR(30) NOT NULL, product_id VARCHAR(42) NOT NULL, vendor_id VARCHAR(42) NOT NULL,
 name VARCHAR(90) NOT NULL, vendor_name VARCHAR(90) NOT NULL, price INT NOT NULL, quantity INT NOT NULL,
 unit VARCHAR(24) NOT NULL, weight_grams INT NOT NULL DEFAULT 1000, photo VARCHAR(60) NOT NULL, packed BOOLEAN NOT NULL DEFAULT FALSE,
 PRIMARY KEY (order_id,product_id), FOREIGN KEY (order_id) REFERENCES market_orders(id), FOREIGN KEY (product_id) REFERENCES fruits(id)
);
CREATE TABLE IF NOT EXISTS shipments (
 order_id VARCHAR(30) PRIMARY KEY, provider VARCHAR(24) NOT NULL, mode_name VARCHAR(12) NOT NULL,
 status VARCHAR(24) NOT NULL, reference_no VARCHAR(90) NOT NULL, message VARCHAR(180) NOT NULL,
 created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY (order_id) REFERENCES market_orders(id)
);
CREATE TABLE IF NOT EXISTS integration_events (
 id VARCHAR(42) PRIMARY KEY, provider VARCHAR(24) NOT NULL, event_name VARCHAR(50) NOT NULL, mode_name VARCHAR(12) NOT NULL DEFAULT 'demo', order_id VARCHAR(30) NOT NULL,
 status VARCHAR(24) NOT NULL, message VARCHAR(200) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS market_visits (visit_day DATE PRIMARY KEY, views INT NOT NULL);

-- Studio v2: additive companion tables; no historical orders, prices or vendor IDs are rewritten.
CREATE TABLE IF NOT EXISTS market_policy (
 id INT PRIMARY KEY, vendor_mode VARCHAR(12) NOT NULL, single_shop VARCHAR(42) NOT NULL, theme VARCHAR(16) NOT NULL,
 accent VARCHAR(7) NOT NULL, base_grams INT NOT NULL, step_grams INT NOT NULL, step_fee INT NOT NULL,
 commission_pct DECIMAL(6,2) NOT NULL, invoice_style VARCHAR(16) NOT NULL, invoice_footer VARCHAR(300) NOT NULL,
 backup_auto BOOLEAN NOT NULL, backup_hours INT NOT NULL, backup_keep INT NOT NULL, books_closed DATE
);
CREATE TABLE IF NOT EXISTS fruit_rules (product_id VARCHAR(42) PRIMARY KEY, featured BOOLEAN NOT NULL, warn_at INT NOT NULL, unit_cost DECIMAL(12,2) NOT NULL, FOREIGN KEY(product_id) REFERENCES fruits(id));
CREATE TABLE IF NOT EXISTS sale_terms (order_id VARCHAR(30) PRIMARY KEY, vendor_mode VARCHAR(12) NOT NULL, commission_pct DECIMAL(6,2) NOT NULL, total_grams BIGINT NOT NULL, cost_total DECIMAL(16,2) NOT NULL, FOREIGN KEY(order_id) REFERENCES market_orders(id));
CREATE TABLE IF NOT EXISTS gl_accounts (code VARCHAR(8) PRIMARY KEY, name VARCHAR(90) NOT NULL, kind VARCHAR(16) NOT NULL);
CREATE TABLE IF NOT EXISTS gl_entries (id VARCHAR(42) PRIMARY KEY, source_ref VARCHAR(110) NOT NULL UNIQUE, entry_day DATE NOT NULL, memo VARCHAR(240) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE IF NOT EXISTS gl_lines (entry_id VARCHAR(42) NOT NULL, line_no INT NOT NULL, account_code VARCHAR(8) NOT NULL, party VARCHAR(100) NOT NULL, debit DECIMAL(18,2) NOT NULL, credit DECIMAL(18,2) NOT NULL, PRIMARY KEY(entry_id,line_no), FOREIGN KEY(entry_id) REFERENCES gl_entries(id), FOREIGN KEY(account_code) REFERENCES gl_accounts(code), CHECK((debit>0 AND credit=0) OR (credit>0 AND debit=0)));
CREATE TABLE IF NOT EXISTS employees (id VARCHAR(42) PRIMARY KEY, name VARCHAR(90) NOT NULL, email VARCHAR(120) NOT NULL UNIQUE, designation VARCHAR(80) NOT NULL, department VARCHAR(80) NOT NULL, joined_on DATE NOT NULL, salary DECIMAL(12,2) NOT NULL, active BOOLEAN NOT NULL, support_agent BOOLEAN NOT NULL, password_hash VARCHAR(255));
CREATE TABLE IF NOT EXISTS attendance (employee_id VARCHAR(42) NOT NULL, work_day DATE NOT NULL, presence VARCHAR(16) NOT NULL, PRIMARY KEY(employee_id,work_day), FOREIGN KEY(employee_id) REFERENCES employees(id));
CREATE TABLE IF NOT EXISTS payroll (employee_id VARCHAR(42) NOT NULL, pay_month VARCHAR(7) NOT NULL, amount DECIMAL(12,2) NOT NULL, entry_id VARCHAR(42) NOT NULL, PRIMARY KEY(employee_id,pay_month), FOREIGN KEY(employee_id) REFERENCES employees(id), FOREIGN KEY(entry_id) REFERENCES gl_entries(id));
CREATE TABLE IF NOT EXISTS trade_docs (id VARCHAR(40) PRIMARY KEY, kind VARCHAR(12) NOT NULL, state_name VARCHAR(16) NOT NULL, order_id VARCHAR(30) UNIQUE, quote_id VARCHAR(40) UNIQUE, customer VARCHAR(90) NOT NULL, address VARCHAR(400) NOT NULL, issue_day DATE NOT NULL, valid_until DATE, layout_name VARCHAR(16) NOT NULL, brand VARCHAR(40) NOT NULL, accent VARCHAR(7) NOT NULL, heading VARCHAR(90) NOT NULL, footer_note VARCHAR(300) NOT NULL, subtotal DECIMAL(16,2) NOT NULL, delivery DECIMAL(14,2) NOT NULL, total DECIMAL(16,2) NOT NULL, total_grams BIGINT NOT NULL, FOREIGN KEY(order_id) REFERENCES market_orders(id));
CREATE TABLE IF NOT EXISTS trade_lines (doc_id VARCHAR(40) NOT NULL, line_no INT NOT NULL, description VARCHAR(100) NOT NULL, quantity INT NOT NULL, unit VARCHAR(24) NOT NULL, weight_grams INT NOT NULL, price DECIMAL(12,2) NOT NULL, PRIMARY KEY(doc_id,line_no), FOREIGN KEY(doc_id) REFERENCES trade_docs(id));
CREATE TABLE IF NOT EXISTS fruit_reviews (id VARCHAR(42) PRIMARY KEY, product_id VARCHAR(42) NOT NULL, order_id VARCHAR(30), author_name VARCHAR(60) NOT NULL, stars INT NOT NULL, comment_text VARCHAR(700) NOT NULL, state_name VARCHAR(16) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, UNIQUE(order_id,product_id), FOREIGN KEY(product_id) REFERENCES fruits(id), FOREIGN KEY(order_id) REFERENCES market_orders(id));
CREATE TABLE IF NOT EXISTS conversations (id VARCHAR(42) PRIMARY KEY, token_hash VARCHAR(64) NOT NULL, state_name VARCHAR(16) NOT NULL, agent_id VARCHAR(42), created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE IF NOT EXISTS chat_messages (id BIGINT AUTO_INCREMENT PRIMARY KEY, conversation_id VARCHAR(42) NOT NULL, speaker VARCHAR(25) NOT NULL, body_text VARCHAR(2500) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY(conversation_id) REFERENCES conversations(id));
CREATE TABLE IF NOT EXISTS subscribers (id VARCHAR(42) PRIMARY KEY, email VARCHAR(120) NOT NULL UNIQUE, state_name VARCHAR(18) NOT NULL, confirm_key VARCHAR(64) NOT NULL, stop_key VARCHAR(64) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE IF NOT EXISTS campaigns (id VARCHAR(42) PRIMARY KEY, subject_line VARCHAR(120) NOT NULL, body_text VARCHAR(4000) NOT NULL, state_name VARCHAR(18) NOT NULL, scheduled_for TIMESTAMP NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE IF NOT EXISTS mail_outbox (id VARCHAR(42) PRIMARY KEY, subscriber_id VARCHAR(42) NOT NULL, purpose VARCHAR(90) NOT NULL, state_name VARCHAR(18) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, UNIQUE(subscriber_id,purpose), FOREIGN KEY(subscriber_id) REFERENCES subscribers(id));
CREATE TABLE IF NOT EXISTS backup_runs (id VARCHAR(42) PRIMARY KEY, trigger_kind VARCHAR(12) NOT NULL, state_name VARCHAR(16) NOT NULL, byte_count BIGINT NOT NULL, sha256 VARCHAR(64) NOT NULL, detail VARCHAR(180) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE IF NOT EXISTS stationery_templates (id VARCHAR(42) PRIMARY KEY, title VARCHAR(60) NOT NULL UNIQUE, layout_name VARCHAR(16) NOT NULL, heading VARCHAR(90) NOT NULL, footer_note VARCHAR(300) NOT NULL, accent VARCHAR(7) NOT NULL, show_address BOOLEAN NOT NULL, show_weights BOOLEAN NOT NULL, price_first BOOLEAN NOT NULL, is_default BOOLEAN NOT NULL);
CREATE TABLE IF NOT EXISTS doc_appearance (doc_id VARCHAR(40) PRIMARY KEY, template_label VARCHAR(60) NOT NULL, show_address BOOLEAN NOT NULL, show_weights BOOLEAN NOT NULL, price_first BOOLEAN NOT NULL, FOREIGN KEY(doc_id) REFERENCES trade_docs(id));

-- Customer vouchers; additive on existing MySQL databases. No edits to historical prices.
CREATE TABLE IF NOT EXISTS customer_coupons (
 id VARCHAR(42) PRIMARY KEY, phone VARCHAR(18) NOT NULL, redeem_code VARCHAR(40) NOT NULL UNIQUE,
 kind VARCHAR(10) NOT NULL, face_value INT NOT NULL, min_subtotal INT NOT NULL, max_discount INT NOT NULL,
 starts_on DATE NOT NULL, ends_on DATE NOT NULL, use_limit INT NOT NULL, used_count INT NOT NULL DEFAULT 0,
 enabled BOOLEAN NOT NULL DEFAULT TRUE, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(phone) REFERENCES customers(phone), CHECK(used_count >= 0 AND used_count <= use_limit)
);
CREATE TABLE IF NOT EXISTS coupon_redemptions (
 order_id VARCHAR(30) PRIMARY KEY, coupon_id VARCHAR(42) NOT NULL, discount_amount INT NOT NULL,
 FOREIGN KEY(order_id) REFERENCES market_orders(id), FOREIGN KEY(coupon_id) REFERENCES customer_coupons(id),
 CHECK(discount_amount > 0)
);

-- Additive identity mapping for Spring Data auditing. Not credentials or login sessions.
CREATE TABLE IF NOT EXISTS audit_actors (
 actor_id INT AUTO_INCREMENT PRIMARY KEY, role_name VARCHAR(24) NOT NULL, subject_id VARCHAR(42) NOT NULL,
 UNIQUE(role_name,subject_id)
);
CREATE TABLE IF NOT EXISTS inventory_edits (
 id VARCHAR(36) PRIMARY KEY, product_id VARCHAR(42) NOT NULL UNIQUE, revision_no INT NOT NULL,
 created_by INT NOT NULL, created_at DATETIME(6) NOT NULL, update_by INT NOT NULL, update_at DATETIME(6) NOT NULL,
 is_active BOOLEAN NOT NULL, FOREIGN KEY(product_id) REFERENCES fruits(id),
 FOREIGN KEY(created_by) REFERENCES audit_actors(actor_id), FOREIGN KEY(update_by) REFERENCES audit_actors(actor_id)
);

-- Access-directory migration (additive, repeatable on an existing store). MarketSeed backfills missing
-- staff after schema init, without replacing credentials, grants, audit IDs, orders or catalog seeds.
CREATE TABLE IF NOT EXISTS access_users (
 id VARCHAR(36) PRIMARY KEY, user_code VARCHAR(40) NOT NULL UNIQUE, username VARCHAR(80) NOT NULL UNIQUE,
 email VARCHAR(120) NOT NULL UNIQUE, role_name VARCHAR(24) NOT NULL, subject_id VARCHAR(42) NOT NULL,
 password_hash VARCHAR(255), revision INT NOT NULL, created_by INT NOT NULL, created_at DATETIME(6) NOT NULL,
 update_by INT NOT NULL, update_at DATETIME(6) NOT NULL, is_active BOOLEAN NOT NULL,
 UNIQUE(role_name,subject_id), FOREIGN KEY(created_by) REFERENCES audit_actors(actor_id),
 FOREIGN KEY(update_by) REFERENCES audit_actors(actor_id)
);
CREATE TABLE IF NOT EXISTS access_grants (
 user_id VARCHAR(36) NOT NULL, feature_key VARCHAR(32) NOT NULL, PRIMARY KEY(user_id,feature_key),
 FOREIGN KEY(user_id) REFERENCES access_users(id)
);

-- Marketplace accounts are separate from delivery contacts and staff identities. No legacy order is claimed by email/phone.
CREATE TABLE IF NOT EXISTS buyer_accounts (
 id VARCHAR(36) PRIMARY KEY, email VARCHAR(120) NOT NULL UNIQUE, display_name VARCHAR(90) NOT NULL,
 password_hash VARCHAR(255) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS buyer_orders (
 order_id VARCHAR(30) PRIMARY KEY, buyer_id VARCHAR(36) NOT NULL,
 FOREIGN KEY(order_id) REFERENCES market_orders(id), FOREIGN KEY(buyer_id) REFERENCES buyer_accounts(id)
);
CREATE TABLE IF NOT EXISTS buyer_threads (
 conversation_id VARCHAR(42) PRIMARY KEY, buyer_id VARCHAR(36) NOT NULL,
 FOREIGN KEY(conversation_id) REFERENCES conversations(id), FOREIGN KEY(buyer_id) REFERENCES buyer_accounts(id)
);
CREATE TABLE IF NOT EXISTS staff_role_policies (
 role_name VARCHAR(24) PRIMARY KEY, feature_keys VARCHAR(512) NOT NULL, revision INT NOT NULL
);
CREATE TABLE IF NOT EXISTS order_notice_contacts (
 order_id VARCHAR(30) PRIMARY KEY, email VARCHAR(120) NOT NULL, FOREIGN KEY(order_id) REFERENCES market_orders(id)
);
CREATE TABLE IF NOT EXISTS commerce_deliveries (
 id VARCHAR(36) PRIMARY KEY, event_key VARCHAR(150) NOT NULL, channel VARCHAR(12) NOT NULL, event_name VARCHAR(50) NOT NULL,
 resource_ref VARCHAR(100) NOT NULL, audience VARCHAR(16) NOT NULL, subject_line VARCHAR(120) NOT NULL, body_text VARCHAR(800) NOT NULL, recipient VARCHAR(120) NOT NULL, state_name VARCHAR(20) NOT NULL,
 created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), attempted_at TIMESTAMP NULL,
 UNIQUE(channel,event_key,recipient), INDEX(state_name,created_at)
);
