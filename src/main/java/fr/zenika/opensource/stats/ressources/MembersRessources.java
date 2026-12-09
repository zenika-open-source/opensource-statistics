package fr.zenika.opensource.stats.ressources;

import fr.zenika.opensource.stats.beans.Member;
import fr.zenika.opensource.stats.exception.DatabaseException;
import fr.zenika.opensource.stats.services.FirestoreServices;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.Optional;

@ApplicationScoped
@Path("/v1/members/")
@Produces(MediaType.APPLICATION_JSON)
public class MembersRessources {

    @Inject
    FirestoreServices firestoreServices;

    @GET
    @Path("/all")
    public Response getAllMembers() throws DatabaseException {
        return Response.ok(firestoreServices.getAllMembers()).build();
    }

    @GET
    @Path("/{memberId}")
    public Response getMember(@PathParam("memberId") String memberId) throws DatabaseException {
        Optional<Member> member = findMemberById(memberId);
        return member.map(value -> Response.ok(value).build())
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND).build());
    }

    @PUT
    @Path("/{memberId}")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response updateMember(@PathParam("memberId") String memberId, Member updatedMember)
            throws DatabaseException {
        if (updatedMember == null) {
            return Response.status(Response.Status.BAD_REQUEST).build();
        }
        Optional<Member> existingMember = findMemberById(memberId);
        if (existingMember.isEmpty()) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        Member member = existingMember.get();
        member.setFirstname(updatedMember.getFirstname());
        member.setName(updatedMember.getName());
        member.setCity(updatedMember.getCity());
        member.setGitlabAccount(updatedMember.getGitlabAccount());

        firestoreServices.createMember(member);
        return Response.ok(member).build();
    }

    private Optional<Member> findMemberById(String memberId) throws DatabaseException {
        return firestoreServices.getAllMembers().stream()
                .filter(member -> memberId.equals(member.getId()))
                .findFirst();
    }

}
