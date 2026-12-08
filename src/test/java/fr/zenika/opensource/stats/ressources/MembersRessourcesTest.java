package fr.zenika.opensource.stats.ressources;

import fr.zenika.opensource.stats.beans.Member;
import fr.zenika.opensource.stats.beans.gitlab.GitLabMember;
import fr.zenika.opensource.stats.services.FirestoreServices;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Collections;
import java.util.List;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.is;

@QuarkusTest
class MembersRessourcesTest {

    @InjectMock
    FirestoreServices firestoreServices;

    @Test
    void test_getAllMembers() throws Exception {
        Mockito.when(firestoreServices.getAllMembers()).thenReturn(Collections.emptyList());

        given().when()
                .get("/v1/members/all")
                .then()
                .statusCode(200);
    }

    @Test
    void test_getMember_found() throws Exception {
        Member member = new Member();
        member.setId("id-test");
        member.setFirstname("Jane");
        member.setName("Doe");
        member.setCity("Paris");

        Mockito.when(firestoreServices.getAllMembers()).thenReturn(List.of(member));

        given().when()
                .get("/v1/members/id-test")
                .then()
                .statusCode(200)
                .body("id", is("id-test"))
                .body("firstname", is("Jane"))
                .body("name", is("Doe"))
                .body("city", is("Paris"));
    }

    @Test
    void test_getMember_notFound() throws Exception {
        Mockito.when(firestoreServices.getAllMembers()).thenReturn(Collections.emptyList());

        given().when()
                .get("/v1/members/unknown-id")
                .then()
                .statusCode(404);
    }

    @Test
    void test_updateMember_found() throws Exception {
        Member existing = new Member();
        existing.setId("id-test");
        existing.setFirstname("Jane");
        existing.setName("Doe");
        existing.setCity("Paris");

        Mockito.when(firestoreServices.getAllMembers()).thenReturn(List.of(existing));

        GitLabMember gitLabMember = new GitLabMember();
        gitLabMember.setId("42");
        gitLabMember.setUsername("jdoe");

        Member updatePayload = new Member();
        updatePayload.setFirstname("Janet");
        updatePayload.setName("Smith");
        updatePayload.setCity("Lyon");
        updatePayload.setGitlabAccount(gitLabMember);

        given()
                .contentType(ContentType.JSON)
                .body(updatePayload)
                .when()
                .put("/v1/members/id-test")
                .then()
                .statusCode(200)
                .body("id", is("id-test"))
                .body("firstname", is("Janet"))
                .body("name", is("Smith"))
                .body("city", is("Lyon"))
                .body("gitlabAccount.username", is("jdoe"));

        Mockito.verify(firestoreServices, Mockito.times(1)).createMember(existing);
    }

    @Test
    void test_updateMember_notFound() throws Exception {
        Mockito.when(firestoreServices.getAllMembers()).thenReturn(Collections.emptyList());

        Member updatePayload = new Member();
        updatePayload.setFirstname("Janet");

        given()
                .contentType(ContentType.JSON)
                .body(updatePayload)
                .when()
                .put("/v1/members/unknown-id")
                .then()
                .statusCode(404);

        Mockito.verify(firestoreServices, Mockito.never()).createMember(Mockito.any());
    }

}
