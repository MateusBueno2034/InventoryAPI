package com.inventoryapi;

import com.inventoryapi.dto.MovementDtos;
import com.inventoryapi.entity.MovementType;
import com.inventoryapi.service.StockService;
import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.PortBinding;
import com.github.dockerjava.api.model.Ports;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class InventoryApiTest {
    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(postgresImage())
            .withCreateContainerCmdModifier(command -> command.getHostConfig().withPortBindings(
                    new PortBinding(Ports.Binding.bindIp("127.0.0.1"), ExposedPort.tcp(5432))));

    private static DockerImageName postgresImage() {
        String image = new ImageFromDockerfile()
                .withFileFromPath("Dockerfile", Path.of("Dockerfile.postgres"))
                .get();
        return DockerImageName.parse(image).asCompatibleSubstituteFor("postgres");
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired StockService stock;

    @Test
    void createsUpdatesAndDeactivatesProductWithHistory() throws Exception {
        long category = createCategory();
        String sku = "CRUD-" + category;
        String product = createProduct(category, sku, "Original", 5);
        mvc.perform(put(product).contentType(MediaType.APPLICATION_JSON)
                        .content(productJson(category, sku, "Atualizado", "")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Atualizado"))
                .andExpect(jsonPath("$.quantity").value(5));
        mvc.perform(get(product)).andExpect(status().isOk()).andExpect(jsonPath("$.active").value(true));
        mvc.perform(delete(product)).andExpect(status().isNoContent());
        mvc.perform(delete(product)).andExpect(status().isNoContent());
        mvc.perform(get(product)).andExpect(jsonPath("$.active").value(false));
        move(product, "ENTRY", 1).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("inactive_product"));
        mvc.perform(get(product + "/movements")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].previousBalance").value(0))
                .andExpect(jsonPath("$.content[0].newBalance").value(5));
    }

    @Test
    void normalizesSkuAndRejectsDuplicatesOnCreateAndUpdate() throws Exception {
        long category = createCategory();
        String sku = "DUP-" + category;
        createProduct(category, sku, "Primeiro", 2);
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content(productJson(category, sku.toLowerCase(java.util.Locale.ROOT), "Segundo",
                                ", \"initialQuantity\": 0")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("duplicate_sku"));
        String other = createProduct(category, "OTHER-" + category, "Outro", 1);
        mvc.perform(put(other).contentType(MediaType.APPLICATION_JSON)
                        .content(productJson(category, sku, "Alteração", "")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("duplicate_sku"));
        mvc.perform(get(other)).andExpect(jsonPath("$.sku").value("OTHER-" + category));
    }

    @Test
    void validatesFieldsJsonAndMissingResources() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("""
                {"sku":"", "name":"", "categoryId":0, "costPrice":-1, "salePrice":1.001,
                "minimumQuantity":-1, "initialQuantity":-1}
                """))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("validation_failed"))
                .andExpect(jsonPath("$.errors[?(@.field == 'costPrice')]").isNotEmpty());
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("invalid_request"));
        mvc.perform(get("/api/products/9223372036854775807"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("product_not_found"));
        mvc.perform(get("/api/products?sort=invalid"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("invalid_sort"));
        String product = createProduct(createCategory(), "VALIDATION", "Produto", 2);
        mvc.perform(post(product + "/movements").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"ENTRY","quantity":1.5}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsCategoriesAndRejectsDuplicateName() throws Exception {
        var name = UUID.randomUUID().toString();
        var body = "{\"name\":\"" + name + "\"}";
        String category = mvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        mvc.perform(get(category)).andExpect(status().isOk()).andExpect(jsonPath("$.name").value(name));
        mvc.perform(get("/api/categories?size=1&sort=name,desc")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
        mvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("duplicate_category"));
    }

    @Test
    void filtersPaginatesAndCalculatesSummary() throws Exception {
        long category = createCategory();
        String sku = "FILTER-A-" + category;
        createProduct(category, sku, "Caderno A", 1);
        createProduct(category, "FILTER-B-" + category, "Caderno B", 7);
        createProduct(category, "FILTER-C-" + category, "Caneta", 12);
        mvc.perform(get("/api/products").param("name", "CADERNO").param("categoryId", Long.toString(category))
                        .param("size", "1").param("page", "1").param("sort", "name,desc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].sku").value(sku))
                .andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(get("/api/products").param("sku", sku.toLowerCase(java.util.Locale.ROOT)))
                .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/products/low-stock?size=100"))
                .andExpect(jsonPath("$.content[?(@.sku == '" + sku + "')]").isNotEmpty());
        long total = jdbc.queryForObject("SELECT sum(quantity) FROM products WHERE active", Long.class);
        double cost = jdbc.queryForObject("SELECT sum(quantity * cost_price) FROM products WHERE active", Double.class);
        mvc.perform(get("/api/products/summary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUnits").value(total))
                .andExpect(jsonPath("$.totalCost").value(cost));
    }

    @Test
    void keepsBalanceAndHistoryConsistentAcrossMovements() throws Exception {
        String product = createProduct(createCategory(), "MOVEMENTS", "Produto", 0);
        String entry = move(product, "ENTRY", 8).andExpect(status().isCreated())
                .andExpect(jsonPath("$.newBalance").value(8)).andReturn().getResponse().getHeader("Location");
        mvc.perform(get(entry)).andExpect(status().isOk()).andExpect(jsonPath("$.type").value("ENTRY"));
        move(product, "EXIT", 3).andExpect(status().isCreated()).andExpect(jsonPath("$.newBalance").value(5));
        move(product, "EXIT", 6).andExpect(status().isConflict());
        move(product, "ADJUSTMENT", 2).andExpect(status().isCreated()).andExpect(jsonPath("$.newBalance").value(2));
        mvc.perform(get(product)).andExpect(jsonPath("$.quantity").value(2));
        mvc.perform(get(product + "/movements")).andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].previousBalance").value(5))
                .andExpect(jsonPath("$.content[3].newBalance").value(0));
    }

    @Test
    void serializesConcurrentWithdrawals() throws Exception {
        String product = createProduct(createCategory(), "CONCURRENT", "Produto", 10);
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<Integer> withdrawal = () -> {
                ready.countDown();
                assertThat(start.await(10, TimeUnit.SECONDS)).isTrue();
                return move(product, "EXIT", 7).andReturn().getResponse().getStatus();
            };
            var first = pool.submit(withdrawal);
            var second = pool.submit(withdrawal);
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            assertThat(new Integer[] {first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)})
                    .containsExactlyInAnyOrder(201, 409);
        }
        mvc.perform(get(product)).andExpect(jsonPath("$.quantity").value(3));
        mvc.perform(get(product + "/movements")).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].previousBalance").value(10))
                .andExpect(jsonPath("$.content[0].newBalance").value(3));
    }

    @Test
    void rollsBackBalanceWhenDatabaseRejectsMovement() throws Exception {
        String product = createProduct(createCategory(), "ROLLBACK", "Produto", 6);
        long id = Long.parseLong(product.substring(product.lastIndexOf('/') + 1));
        var movementWithInvalidNote = new MovementDtos.Create(MovementType.ENTRY, 2, "x".repeat(501));

        assertThatThrownBy(() -> stock.move(id, movementWithInvalidNote))
                .isInstanceOf(DataIntegrityViolationException.class);
        mvc.perform(get(product)).andExpect(jsonPath("$.quantity").value(6));
        mvc.perform(get(product + "/movements")).andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void openApiExposesOperations() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.info.version").value("0.1.0"))
                .andExpect(jsonPath("$.paths['/api/products/{productId}/movements'].post.responses['409']").exists())
                .andExpect(jsonPath("$.components.schemas.MovementCreate.properties.type").exists())
                .andExpect(jsonPath("$.components.schemas.ProductCreate.properties.initialQuantity").exists())
                .andExpect(jsonPath("$.components.schemas.CategoryCreate.properties.name").exists())
                .andExpect(jsonPath("$.components.schemas.MovementView.properties.previousBalance").exists())
                .andExpect(jsonPath("$.components.schemas.ProductView.properties.sku").exists())
                .andExpect(jsonPath("$.components.schemas.CategoryView.properties.description").exists());
    }

    private long createCategory() throws Exception {
        String location = mvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }

    private String createProduct(long category, String sku, String name, int quantity) throws Exception {
        return mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content(productJson(category, sku, name, ", \"initialQuantity\": " + quantity)))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
    }

    private String productJson(long category, String sku, String name, String extra) {
        return """
                {"sku":"%s","name":"%s","categoryId":%d,"costPrice":2.10,"salePrice":5.00,"minimumQuantity":3%s}
                """.formatted(sku, name, category, extra);
    }

    private ResultActions move(String product, String type, int quantity) throws Exception {
        return mvc.perform(post(product + "/movements").contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\":\"%s\",\"quantity\":%d}".formatted(type, quantity)));
    }
}
