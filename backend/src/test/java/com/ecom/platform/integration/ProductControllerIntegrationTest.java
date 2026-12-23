package com.ecom.platform.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import com.ecom.platform.product.entity.Category;
import com.ecom.platform.product.repository.CategoryRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * WHY Testcontainers (a REAL MySQL in Docker) instead of H2 (an in-memory
 * fake database) for this test: H2 is NOT MySQL - it has different SQL
 * dialect quirks, different behavior for things like CHECK constraints,
 * ENUM columns, and AUTO_INCREMENT semantics. A test passing against H2
 * can still FAIL against real MySQL in production - defeating the whole
 * point of an "integration" test, which is supposed to prove the app
 * works against what it will ACTUALLY run against. Testcontainers spins
 * up the real thing in a throwaway Docker container, used only for the
 * test's lifetime, then destroyed - genuine confidence, no shared state
 * between test runs.
 *
 * WHY @SpringBootTest(webEnvironment = RANDOM_PORT) + MockMvc here:
 * this test exercises the FULL stack - real Spring context, real
 * controller, real service, real repository, real (containerized)
 * database, real Flyway migrations running against it - the closest
 * thing to testing the actual deployed application short of an actual
 * running server hit with a real HTTP client.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Testcontainers
@DisplayName("Product API integration tests (Testcontainers MySQL)")
class ProductControllerIntegrationTest {

    // WHY @Container + @ServiceConnection (Spring Boot 3.1+ feature):
    // @ServiceConnection automatically wires this container's JDBC URL/
    // credentials into Spring's DataSource configuration - no manual
    // @DynamicPropertySource boilerplate needed for the basic connection
    // properties, though we still need one below for anything
    // @ServiceConnection doesn't cover.
	@MockBean
    private KafkaTemplate<String, Object> kafkaTemplate;
	@Container
	@ServiceConnection
	static MySQLContainer mysql = new MySQLContainer<>("mysql:8.0")
	        .withDatabaseName("ecommerce_test");
	
	@Container
	@ServiceConnection
	static KafkaContainer kafka = new KafkaContainer(
	    DockerImageName.parse("confluentinc/cp-kafka:7.5.0")
	);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CategoryRepository categoryRepository;

    private Long categoryId;

    @DynamicPropertySource
    static void flywayProperties(DynamicPropertyRegistry registry) {
        // WHY explicitly point Flyway at the SAME container connection
        // details: ensures the V1-V5 migration scripts run against THIS
        // throwaway test database, creating the real schema (tables,
        // constraints, seeded roles) fresh for every test run - not
        // relying on `ddl-auto` to improvise a schema that might not
        // match production's actual structure.
        registry.add("spring.flyway.url", mysql::getJdbcUrl);
        registry.add("spring.flyway.user", mysql::getUsername);
        registry.add("spring.flyway.password", mysql::getPassword);
    }

    @BeforeEach
    void setUp() {
        Category category = categoryRepository.save(Category.builder().name("Test Category").build());
        categoryId = category.getId();
    }

    @Test
    @DisplayName("POST /api/v1/products creates a product and it's retrievable via GET")
    @WithMockUser(roles = "ADMIN") // WHY: create is @PreAuthorize-protected (Phase 4) - simulates an authenticated admin without a real JWT/login flow
    void createAndRetrieveProduct() throws Exception {
        String requestBody = """
                {
                  "name": "Integration Test Widget",
                  "description": "A widget for testing",
                  "price": 29.99,
                  "stockQty": 50,
                  "categoryId": %d,
                  "imageUrls": []
                }
                """.formatted(categoryId);

        String responseJson = mockMvc.perform(post("/api/v1/products")
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Integration Test Widget"))
                .andReturn().getResponse().getContentAsString();

        Long createdId = objectMapper.readTree(responseJson).path("data").path("id").asLong();

        // WHY fetch it back via a SEPARATE GET request rather than just
        // trusting the POST response: proves the data was actually
        // PERSISTED to the real database (and re-readable via a fresh
        // query, including the @EntityGraph-joined category), not just
        // held in memory and echoed back.
        mockMvc.perform(get("/api/v1/products/" + createdId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.categoryName").value("Test Category"))
                .andExpect(jsonPath("$.data.stockQty").value(50));
    }

    @Test
    @DisplayName("POST /api/v1/products without ADMIN/SELLER role returns 403")
    @WithMockUser(roles = "CUSTOMER")
    void createProduct_forbiddenForCustomer() throws Exception {
        String requestBody = """
                {"name": "x", "price": 10, "stockQty": 1, "categoryId": %d, "imageUrls": []}
                """.formatted(categoryId);

        mockMvc.perform(post("/api/v1/products")
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/v1/products/{id} returns 404 for a non-existent product")
    void getProduct_returnsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/products/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errors[0].code").value("RESOURCE_NOT_FOUND"));
    }
}