package com.leonardo.ordertests;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

class OrderApiTest {

    private static final String BASE_URL = System.getProperty("api.base.url", "http://localhost:8080");

    @BeforeAll
    static void setUp() {
        RestAssured.baseURI = BASE_URL;
    }

    @Test
    void shouldCreateOrder() {
        String customer = "Customer-" + UUID.randomUUID();

        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "customer": "%s",
                          "product": "Notebook",
                          "price": 4500.00
                        }
                        """.formatted(customer))
        .when()
                .post("/orders")
        .then()
                .statusCode(200)
                .body("customer", equalTo(customer))
                .body("product", equalTo("Notebook"))
                .body("price", equalTo(4500.00f))
                .body("id", notNullValue());
    }

    @Test
    void shouldListOrders() {
        given()
                .when()
                .get("/orders")
        .then()
                .statusCode(200)
                .body("$", hasSize(greaterThanOrEqualTo(0)));
    }

    @Test
    void shouldListOrdersContainingCreatedOrder() {
        String customer = "ListCheck-" + UUID.randomUUID();

        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "customer": "%s",
                          "product": "Mouse",
                          "price": 120.50
                        }
                        """.formatted(customer))
        .when()
                .post("/orders")
        .then()
                .statusCode(200);

        given()
                .when()
                .get("/orders")
        .then()
                .statusCode(200)
                .body("find { it.customer == '%s' }".formatted(customer), notNullValue());
    }

    @Test
    void shouldRejectOrderWithInvalidPrice() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "customer": "Leonardo",
                          "product": "Notebook",
                          "price": 0
                        }
                        """)
        .when()
                .post("/orders")
        .then()
                .statusCode(400)
                .body("message", equalTo("Price must be greater than zero"));
    }

    @Test
    void shouldImportOrdersFromExcelFile() {
        File file = new File("../excel/file.xlsx");

        given()
                .contentType(ContentType.MULTIPART)
                .multiPart("file", file)
        .when()
                .post("/orders/import")
        .then()
                .statusCode(200)
                .body("importedCount", equalTo(3))
                .body("errors", empty());
    }

    @Test
    void shouldRejectExcelFileWithInvalidData() {
        File file = new File("../excel/fileforcerror.xlsx");

        given()
                .contentType(ContentType.MULTIPART)
                .multiPart("file", file)
        .when()
                .post("/orders/import")
        .then()
                .statusCode(400)
                .body("importedCount", equalTo(0))
                .body("errors", hasSize(greaterThan(0)));
    }

    @Test
    void shouldRejectEmptyFileUpload() throws Exception {
        File emptyFile = File.createTempFile("empty", ".xlsx");
        emptyFile.deleteOnExit();

        given()
                .contentType(ContentType.MULTIPART)
                .multiPart("file", emptyFile)
        .when()
                .post("/orders/import")
        .then()
                .statusCode(400)
                .body("errors", hasItem("File is required"));
    }
}
