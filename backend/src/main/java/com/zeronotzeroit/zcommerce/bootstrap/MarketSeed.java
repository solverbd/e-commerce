package com.zeronotzeroit.zcommerce.bootstrap;

import com.fasterxml.jackson.databind.*;
import com.zeronotzeroit.zcommerce.access.service.DirectoryService;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import com.zeronotzeroit.zcommerce.studio.service.impl.Studio;
import org.springframework.boot.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class MarketSeed implements ApplicationRunner {

    private static final String STORE_NAME = "Z Commerce";
    private static final String SUPPORT_EMAIL = "hello@zcommerce.example";
    final MarketRepository db;
    final ObjectMapper json;
    final boolean demo;
    final Studio studio;

    private final DirectoryService directory;

    MarketSeed(DirectoryService directory,
        MarketRepository db,
        ObjectMapper json,
        Studio studio,
        @org.springframework.beans.factory.annotation.Value("${app.demo}") boolean demo
    ) {
        this.directory = directory;
        this.db = db;
        this.json = json;
        this.demo = demo;
        this.studio = studio;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        if (db.count("SELECT COUNT(*) FROM site_settings") > 0) {
            // Only replace the exact factory defaults. Custom names/addresses and issued documents are merchant data.
            db.write("UPDATE site_settings SET name=? WHERE id=1 AND CAST(name AS BINARY)=?", STORE_NAME, "FruitPop");
            db.write("UPDATE site_settings SET support_email=? WHERE id=1 AND CAST(support_email AS BINARY)=?",
                SUPPORT_EMAIL, "hello@fruitpop.example");
            studio.seed(demo);
            directory.backfill();
            return;
        }
        var seed = json.readTree(new ClassPathResource("seed.json").getInputStream());
        for (var s : seed.get("shops"))
            db.write(
                "INSERT INTO shops(id,name,location,bio,color) VALUES(?,?,?,?,?)",
                s.get("id").asText(),
                s.get("name").asText(),
                s.get("location").asText(),
                s.get("bio").asText(),
                s.get("color").asText()
            );
        int position = 0;
        for (var f : seed.get("fruits"))
            db.write(
                "INSERT INTO fruits(id,vendor_id,name,category,price,unit,stock,badge,photo,color,description,position_no) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                f.get(0).asText(),
                f.get(1).asText(),
                f.get(2).asText(),
                f.get(3).asText(),
                f.get(4).asInt(),
                f.get(5).asText(),
                f.get(6).asInt(),
                f.get(7).asText(),
                f.get(8).asText(),
                f.get(9).asText(),
                f.get(10).asText(),
                ++position
            );
        db.write(
            "UPDATE fruits SET weight_grams=CASE unit WHEN '500 g' THEN 500 WHEN '250 g' THEN 250 WHEN 'dozen' THEN 1200 WHEN 'piece' THEN 1400 ELSE 1000 END"
        );
        db.write(
            "INSERT INTO site_settings VALUES(1,?,?,60,1500,false,false,'steadfast')", STORE_NAME, SUPPORT_EMAIL
        );
        String[][] services = {
            { "steadfast", "Steadfast", "Shipping" },
            { "redx", "RedX", "Shipping" },
            { "pathao", "Pathao Courier", "Shipping" },
            { "sslcommerz", "SSLCommerz", "Payment" },
            { "analytics", "Analytics webhook", "Analytics" },
            { "crm", "Customer CRM", "CRM" },
        };
        for (var p : services)
            db.write(
                "INSERT INTO integrations(code,name,kind,enabled) VALUES(?,?,?,?)",
                p[0],
                p[1],
                p[2],
                demo
            );
        studio.seed(demo);
        directory.backfill();
    }
}
