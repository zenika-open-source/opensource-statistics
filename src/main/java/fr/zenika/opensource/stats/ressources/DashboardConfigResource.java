package fr.zenika.opensource.stats.ressources;

import fr.zenika.opensource.stats.exception.DatabaseException;
import fr.zenika.opensource.stats.services.FirestoreServices;
import io.quarkus.logging.Log;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;

@ApplicationScoped
@Path("/v1/dashboard")
public class DashboardConfigResource {

    @Inject
    FirestoreServices firestoreServices;

    @ConfigProperty(name = "organization.display-name")
    String organizationDisplayName;

    @ConfigProperty(name = "organization.name")
    String organizationName;

    @ConfigProperty(name = "oss.stats.sync.buttons.enabled", defaultValue = "false")
    boolean syncButtonsEnabled;

    public record DashboardConfig(
            String organizationDisplayName,
            String organizationName,
            boolean syncButtonsEnabled,
            String lastExecutionDate) {
    }

    @GET
    @Path("/config")
    @Produces(MediaType.APPLICATION_JSON)
    public Response getConfig() {
        String lastExecutionDate = null;
        try {
            lastExecutionDate = firestoreServices.getLastExecutionDate();
        } catch (DatabaseException e) {
            Log.warn("Unable to retrieve last execution date from Firestore", e);
        }
        DashboardConfig config = new DashboardConfig(
                organizationDisplayName,
                organizationName,
                syncButtonsEnabled,
                lastExecutionDate);
        return Response.ok(config).build();
    }
}
