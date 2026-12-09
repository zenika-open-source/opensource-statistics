package fr.zenika.opensource.stats.ressources;

import fr.zenika.opensource.stats.exception.DatabaseException;
import fr.zenika.opensource.stats.services.FirestoreServices;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.nullValue;

@QuarkusTest
class DashboardConfigResourceTest {

    @InjectMock
    FirestoreServices firestoreServices;

    @Test
    void test_getConfig() throws DatabaseException {
        Mockito.when(firestoreServices.getLastExecutionDate()).thenReturn("08/12/2026 13:00:00");

        given().when()
                .get("/v1/dashboard/config")
                .then()
                .statusCode(200)
                .body("organizationDisplayName", is("Zenika"))
                .body("organizationName", is("zenika-open-source"))
                .body("syncButtonsEnabled", is(false))
                .body("lastExecutionDate", is("08/12/2026 13:00:00"));
    }

    @Test
    void test_getConfig_withoutLastExecutionDate() throws DatabaseException {
        Mockito.when(firestoreServices.getLastExecutionDate()).thenReturn(null);

        given().when()
                .get("/v1/dashboard/config")
                .then()
                .statusCode(200)
                .body("organizationDisplayName", is("Zenika"))
                .body("organizationName", is("zenika-open-source"))
                .body("syncButtonsEnabled", is(false))
                .body("lastExecutionDate", nullValue());
    }

    @Test
    void test_getConfig_whenFirestoreFails() throws DatabaseException {
        Mockito.when(firestoreServices.getLastExecutionDate())
                .thenThrow(new DatabaseException(new RuntimeException("Firestore unavailable")));

        given().when()
                .get("/v1/dashboard/config")
                .then()
                .statusCode(200)
                .body("organizationDisplayName", is("Zenika"))
                .body("organizationName", is("zenika-open-source"))
                .body("syncButtonsEnabled", is(false))
                .body("lastExecutionDate", nullValue());
    }
}
