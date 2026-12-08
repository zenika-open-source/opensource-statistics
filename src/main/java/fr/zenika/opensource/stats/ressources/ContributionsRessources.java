package fr.zenika.opensource.stats.ressources;

import fr.zenika.opensource.stats.exception.DatabaseException;
import fr.zenika.opensource.stats.services.FirestoreServices;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Response;

@ApplicationScoped
@Path("/v1/contributions/")
public class ContributionsRessources {
    private final FirestoreServices firestoreServices;

    @jakarta.inject.Inject
    public ContributionsRessources(FirestoreServices firestoreServices) {
        this.firestoreServices = firestoreServices;
    }

    @GET
    @Path("/member/{memberId}")
    public Response getContributionsByMember(@PathParam("memberId") String memberId) throws DatabaseException {
        return Response.ok(firestoreServices.getContributionsForAMemberOrderByYear(memberId)).build();
    }

    @GET
    @Path("/")
    public Response getContributionsForAMonth(@QueryParam("year") int year, @QueryParam("month") String month)
            throws DatabaseException {
        return Response.ok(firestoreServices.getContributionsForAYearAndMonthOrderByMonth(year, month)).build();
    }

    @GET
    @Path("/year/{year}")
    public Response getContributionsForYear(@PathParam("year") int year) throws DatabaseException {
        return Response.ok(firestoreServices.getStatsForYear(year)).build();
    }

    @GET
    @Path("/all")
    public Response getAllContributions() throws DatabaseException {
        return Response.ok(firestoreServices.getAllStats()).build();
    }

}
