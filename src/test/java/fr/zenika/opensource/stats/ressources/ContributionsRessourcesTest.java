package fr.zenika.opensource.stats.ressources;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import fr.zenika.opensource.stats.beans.gcp.StatsContribution;
import fr.zenika.opensource.stats.exception.DatabaseException;
import fr.zenika.opensource.stats.services.FirestoreServices;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.is;

@QuarkusTest
public class ContributionsRessourcesTest {

    @InjectMock
    FirestoreServices firestoreServices;

    @Test
    void test_getContributionsByMember() throws DatabaseException {
        // GIVEN: We define the behavior of our mocked service
        String memberId = "test-member";
        StatsContribution fakeContribution = new StatsContribution();
        fakeContribution.setGithubHandle(memberId);
        fakeContribution.setYear("2024");
        fakeContribution.setMonth("October");
        fakeContribution.setNumberOfContributionsOnGitHub(100);

        // When firestoreServices.getContributionsForAMemberOrderByYear is called with
        // "test-member", return our fake data
        Mockito.when(firestoreServices.getContributionsForAMemberOrderByYear(memberId))
                .thenReturn(List.of(fakeContribution));

        // WHEN: We call the REST endpoint
        given()
                .when().get("/v1/contributions/member/" + memberId) // Assuming this is the correct endpoint path
                .then()
                .statusCode(200)
                .body("size()", is(1)) // Assert the list contains one item
                .body("[0].githubHandle", is(memberId))
                .body("[0].numberOfContributionsOnGitHub", is(100));

        // Verify that the service method was called exactly once
        Mockito.verify(firestoreServices, Mockito.times(1)).getContributionsForAMemberOrderByYear(memberId);
    }

    @Test
    void test_getContributionsForYear() throws DatabaseException {
        StatsContribution fakeContribution = new StatsContribution();
        fakeContribution.setGithubHandle("test-member");
        fakeContribution.setYear("2024");
        fakeContribution.setMonth("May");
        fakeContribution.setNumberOfContributionsOnGitHub(42);

        Mockito.when(firestoreServices.getStatsForYear(2024))
                .thenReturn(List.of(fakeContribution));

        given()
                .when().get("/v1/contributions/year/2024")
                .then()
                .statusCode(200)
                .body("size()", is(1))
                .body("[0].year", is("2024"))
                .body("[0].numberOfContributionsOnGitHub", is(42));

        Mockito.verify(firestoreServices, Mockito.times(1)).getStatsForYear(2024);
    }

    @Test
    void test_getAllContributions() throws DatabaseException {
        StatsContribution fakeContribution = new StatsContribution();
        fakeContribution.setGithubHandle("test-member");
        fakeContribution.setYear("2025");
        fakeContribution.setMonth("January");
        fakeContribution.setNumberOfContributionsOnGitLab(15);

        Mockito.when(firestoreServices.getAllStats())
                .thenReturn(List.of(fakeContribution));

        given()
                .when().get("/v1/contributions/all")
                .then()
                .statusCode(200)
                .body("size()", is(1))
                .body("[0].year", is("2025"))
                .body("[0].numberOfContributionsOnGitLab", is(15));

        Mockito.verify(firestoreServices, Mockito.times(1)).getAllStats();
    }
}