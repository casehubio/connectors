package io.casehub.connectors.fixture;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class FixtureResourceTest {

    @Test
    void listConnectors() {
        given()
            .when().get("/api/fixture/connectors")
            .then()
                .statusCode(200)
                .body("$", hasSize(greaterThan(0)))
                .body("id", hasItem("numbrrs"));
    }

    @Test
    void setupStatusForKnownConnector() {
        given()
            .when().get("/api/fixture/connectors/numbrrs/setup-status")
            .then()
                .statusCode(200)
                .body("connectorId", is("numbrrs"));
    }

    @Test
    void setupStatusForUnknownConnector() {
        given()
            .when().get("/api/fixture/connectors/nonexistent/setup-status")
            .then()
                .statusCode(404);
    }

    @Test
    void storeAndDeleteCredential() {
        given()
            .contentType("text/plain")
            .body("test-key-value")
            .when().put("/api/fixture/connectors/numbrrs/credentials/api-key")
            .then()
                .statusCode(200)
                .body("connectorId", is("numbrrs"));

        given()
            .when().delete("/api/fixture/connectors/numbrrs/credentials/api-key")
            .then()
                .statusCode(204);
    }

    @Test
    void dataEndpointReturnsForMobile() {
        given()
            .when().get("/api/fixture/connectors/numbrrs/data")
            .then()
                .statusCode(anyOf(is(200), is(503)));
    }
}
