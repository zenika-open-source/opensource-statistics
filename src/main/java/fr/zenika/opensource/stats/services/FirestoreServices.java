package fr.zenika.opensource.stats.services;

import com.google.api.core.ApiFuture;
import com.google.cloud.firestore.*;
import io.quarkus.cache.CacheInvalidateAll;
import io.quarkus.cache.CacheResult;
import fr.zenika.opensource.stats.beans.Member;
import fr.zenika.opensource.stats.beans.Project;
import fr.zenika.opensource.stats.beans.gcp.StatsContribution;
import fr.zenika.opensource.stats.config.FirestoreCollections;
import fr.zenika.opensource.stats.exception.DatabaseException;
import fr.zenika.opensource.stats.mapper.MemberMapper;
import fr.zenika.opensource.stats.mapper.ProjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.annotation.PostConstruct;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.time.Month;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

@ApplicationScoped
public class FirestoreServices {

    private static final long FIRESTORE_TIMEOUT_SECONDS = 15;

    @Inject
    Firestore firestore;

    @Inject
    @ConfigProperty(name = "firestore.collection.prefix")
    java.util.Optional<String> collectionPrefix;

    @PostConstruct
    void init() {
        FirestoreCollections.setPrefix(collectionPrefix.orElse(""));
    }

    /**
     * Create one member in the databse.
     *
     * @param zMember the member to create.
     */
    @CacheInvalidateAll(cacheName = "members-cache")
    public void createMember(Member zMember) throws DatabaseException {
        createDocument(MemberMapper.mapMemberToMap(zMember), FirestoreCollections.MEMBERS.getValue(), zMember.getId());
    }

    private <T> T awaitFuture(ApiFuture<T> future) throws DatabaseException {
        try {
            return future.get(FIRESTORE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DatabaseException(e);
        } catch (ExecutionException | TimeoutException e) {
            throw new DatabaseException(e);
        }
    }

    @CacheResult(cacheName = "members-cache")
    public List<Member> getAllMembers() throws DatabaseException {
        CollectionReference zmembers = firestore.collection(FirestoreCollections.MEMBERS.getValue());
        ApiFuture<QuerySnapshot> querySnapshot = zmembers.get();
        return awaitFuture(querySnapshot).getDocuments().stream()
                .map(MemberMapper::mapFirestoreMemberToMember)
                .collect(Collectors.toList());
    }

    /**
     * Remove stats for a GitHub account for a specific year.
     *
     * @param githubMember : GitHub login
     * @param year         : year to delete
     * @throws DatabaseException exception
     */
    @CacheInvalidateAll(cacheName = "contributions-cache")
    public void deleteStatsForAGitHubAccountForAYear(String githubMember, int year) throws DatabaseException {
        CollectionReference zStats = firestore.collection(FirestoreCollections.STATS.getValue());
        Query query = zStats.whereEqualTo("githubHandle", githubMember).whereEqualTo("year", String.valueOf(year));
        List<QueryDocumentSnapshot> stats = awaitFuture(query.get()).getDocuments();
        if (stats.isEmpty()) {
            return;
        }
        // Use a WriteBatch for atomic and efficient bulk deletes
        WriteBatch batch = firestore.batch();
        for (QueryDocumentSnapshot document : stats) {
            batch.delete(document.getReference());
        }
        awaitFuture(batch.commit()); // Wait for the batch to complete
    }

    /**
     * Save stats for a specific source (GitHub or GitLab) for a specific month of a
     * year.
     *
     * @param statsContribution : stats to save
     */
    @CacheInvalidateAll(cacheName = "contributions-cache")
    public void saveStats(StatsContribution statsContribution) throws DatabaseException {
        // Use deterministic ID including source and member ID to prevent duplicates
        String documentId = String.format("%s-%s-%s-%s",
                statsContribution.getYear(),
                statsContribution.getMonth(),
                statsContribution.getIdMember(),
                statsContribution.getSource());

        awaitFuture(firestore.collection(FirestoreCollections.STATS.getValue())
                .document(documentId)
                .set(statsContribution));
    }

    /**
     * Delete stats for a specific source and year.
     *
     * @param year   : the year that we want to remove stats
     * @param source : the source (GitHub or GitLab)
     * @throws DatabaseException exception
     */
    @CacheInvalidateAll(cacheName = "contributions-cache")
    public void deleteStatsBySourceForYear(int year, String source) throws DatabaseException {
        CollectionReference zStats = firestore.collection(FirestoreCollections.STATS.getValue());
        Query query = zStats.whereEqualTo("year", String.valueOf(year)).whereEqualTo("source", source);
        deleteDocumentsByQuery(query);
    }

    private void deleteDocumentsByQuery(Query query) throws DatabaseException {
        List<QueryDocumentSnapshot> documents = awaitFuture(query.get()).getDocuments();
        if (documents.isEmpty()) {
            return;
        }

        final int BATCH_SIZE = 500;
        for (int i = 0; i < documents.size(); i += BATCH_SIZE) {
            WriteBatch batch = firestore.batch();
            List<QueryDocumentSnapshot> batchFiles = documents.subList(i,
                    Math.min(i + BATCH_SIZE, documents.size()));

            for (QueryDocumentSnapshot document : batchFiles) {
                batch.delete(document.getReference());
            }
            awaitFuture(batch.commit());
        }
    }

    /**
     * Create a project in the Firestore database.
     *
     * @param project the project to create.
     */
    @CacheInvalidateAll(cacheName = "projects-cache")
    public void createProject(Project project) throws DatabaseException {
        createDocument(project, FirestoreCollections.PROJECTS.getValue(), project.getId());
    }

    /**
     * Retrieve all projects from the Firestore database.
     *
     * @return a list of all projects.
     */
    @CacheResult(cacheName = "projects-cache")
    public List<Project> getAllProjects() throws DatabaseException {
        CollectionReference zProjects = firestore.collection(FirestoreCollections.PROJECTS.getValue());
        return awaitFuture(zProjects.get()).getDocuments().stream()
                .map(ProjectMapper::mapFirestoreProjectToProject)
                .filter(Project::isPublic)
                .collect(Collectors.toList());
    }

    /**
     * Remove all projects from the Firestore database.
     *
     * @throws DatabaseException exception
     */
    @CacheInvalidateAll(cacheName = "projects-cache")
    public void deleteAllProjects() throws DatabaseException {
        deleteAllDocuments(FirestoreCollections.PROJECTS);
    }

    /**
     * Remove all GitHub projects from the Firestore database.
     *
     * @throws DatabaseException exception
     */
    @CacheInvalidateAll(cacheName = "projects-cache")
    public void deleteAllGitHubProjects() throws DatabaseException {
        deleteProjectsBySource("GitHub");
    }

    /**
     * Remove all GitLab projects from the Firestore database.
     *
     * @throws DatabaseException exception
     */
    @CacheInvalidateAll(cacheName = "projects-cache")
    public void deleteAllGitLabProjects() throws DatabaseException {
        deleteProjectsBySource("GitLab");
    }

    /**
     * Remove all GitHub Organization projects from the Firestore database.
     *
     * @throws DatabaseException exception
     */
    @CacheInvalidateAll(cacheName = "projects-cache")
    public void deleteAllGitHubOrganizationProjects() throws DatabaseException {
        deleteProjectsBySource("GitHub Organization");
    }

    private void deleteProjectsBySource(String source) throws DatabaseException {
        CollectionReference zProjects = firestore.collection(FirestoreCollections.PROJECTS.getValue());
        Query query = zProjects.whereEqualTo("source", source);
        List<QueryDocumentSnapshot> documents = awaitFuture(query.get()).getDocuments();
        if (documents.isEmpty()) {
            return;
        }
        WriteBatch batch = firestore.batch();
        for (QueryDocumentSnapshot document : documents) {
            batch.delete(document.getReference());
        }
        awaitFuture(batch.commit());
    }

    /**
     * Remove all members
     *
     * @throws DatabaseException exception
     */
    @CacheInvalidateAll(cacheName = "members-cache")
    public void deleteAllMembers() throws DatabaseException {
        deleteAllDocuments(FirestoreCollections.MEMBERS);
    }

    /**
     * Delete a single member by id.
     *
     * @param memberId the id of the member document to delete.
     * @throws DatabaseException exception
     */
    @CacheInvalidateAll(cacheName = "members-cache")
    public void deleteMember(String memberId) throws DatabaseException {
        awaitFuture(firestore.collection(FirestoreCollections.MEMBERS.getValue())
                .document(memberId)
                .delete());
    }

    /**
     * Create a document in the Firestore database.
     *
     * @param document       the document to create.
     * @param collectionPath the path of the collection in which to create the
     *                       document.
     * @param documentId     the id of the document to create.
     * @param <T>            the type of the document to create.
     */
    public <T> void createDocument(T document, String collectionPath, String documentId) throws DatabaseException {
        awaitFuture(firestore.collection(collectionPath).document(documentId).set(document));
    }

    /**
     * Delete all documents in a specific Firestore collection.
     *
     * @param collectionType the type of collection to delete.
     * @param <T>            the type of document
     * @throws DatabaseException exception
     */
    public <T> void deleteAllDocuments(FirestoreCollections collectionType) throws DatabaseException {
        if (collectionType.getValue() == null) {
            throw new IllegalArgumentException("Collection name cannot be null");
        }
        CollectionReference collection = firestore.collection(collectionType.getValue());
        List<QueryDocumentSnapshot> documents = awaitFuture(collection.get()).getDocuments();
        if (documents.isEmpty()) {
            return;
        }
        WriteBatch batch = firestore.batch();
        for (QueryDocumentSnapshot document : documents) {
            batch.delete(document.getReference());
        }
        awaitFuture(batch.commit());
    }

    @CacheResult(cacheName = "contributions-cache")
    public List<StatsContribution> getStatsForYear(int year) throws DatabaseException {
        CollectionReference zStats = firestore.collection(FirestoreCollections.STATS.getValue());
        Query query = zStats.whereEqualTo("year", String.valueOf(year));
        return awaitFuture(query.get()).getDocuments().stream()
                .map(document -> document.toObject(StatsContribution.class))
                .collect(Collectors.toList());
    }

    @CacheResult(cacheName = "contributions-cache")
    public List<StatsContribution> getContributionsForAMemberOrderByYear(String memberId) throws DatabaseException {
        CollectionReference zStats = firestore.collection(FirestoreCollections.STATS.getValue());
        Query query = zStats.whereEqualTo("githubHandle", memberId);
        return awaitFuture(query.get()).getDocuments().stream()
                .map(document -> document.toObject(StatsContribution.class))
                .sorted(Comparator.comparing(StatsContribution::getYear).reversed()
                        .thenComparing(s -> Month.valueOf(s.getMonth().toUpperCase()).getValue(),
                                Comparator.reverseOrder()))
                .collect(Collectors.toList());
    }

    @CacheResult(cacheName = "contributions-cache")
    public List<StatsContribution> getContributionsForMember(String memberId) throws DatabaseException {
        CollectionReference zStats = firestore.collection(FirestoreCollections.STATS.getValue());
        Query query = zStats.whereEqualTo("idMember", memberId);
        return awaitFuture(query.get()).getDocuments().stream()
                .map(document -> document.toObject(StatsContribution.class))
                .sorted(Comparator.comparing(StatsContribution::getYear).reversed()
                        .thenComparing(s -> Month.valueOf(s.getMonth().toUpperCase()).getValue(),
                                Comparator.reverseOrder()))
                .collect(Collectors.toList());
    }

    public List<StatsContribution> getContributionsForAYearAndMonthOrderByMonth(int year, String month)
            throws DatabaseException {
        CollectionReference zStats = firestore.collection(FirestoreCollections.STATS.getValue());
        Query query = zStats.whereEqualTo("year", String.valueOf(year)).whereEqualTo("month", month);
        return awaitFuture(query.get()).getDocuments().stream()
                .map(document -> document.toObject(StatsContribution.class))
                .sorted((s1, s2) -> s2.getMonth().compareTo(s1.getMonth()))
                .collect(java.util.stream.Collectors.toList());
    }

    @CacheResult(cacheName = "contributions-cache")
    public List<StatsContribution> getAllStats() throws DatabaseException {
        CollectionReference zStats = firestore.collection(FirestoreCollections.STATS.getValue());
        return awaitFuture(zStats.get()).getDocuments().stream()
                .map(document -> document.toObject(StatsContribution.class))
                .collect(Collectors.toList());
    }

    /**
     * Check if a member has any statistics records for a specific year and source.
     *
     * @param memberId the internal member ID.
     * @param year     the year to check.
     * @param source   the source (GitHub or GitLab).
     * @return true if at least one record exists.
     * @throws DatabaseException if the database query fails.
     */
    public boolean hasStatsForMemberAndYear(String memberId, int year, String source) throws DatabaseException {
        CollectionReference zStats = firestore.collection(FirestoreCollections.STATS.getValue());
        Query query = zStats.whereEqualTo("idMember", memberId)
                .whereEqualTo("year", String.valueOf(year))
                .whereEqualTo("source", source)
                .limit(1);
        return !awaitFuture(query.get()).getDocuments().isEmpty();
    }

    @CacheInvalidateAll(cacheName = "params-cache")
    public void saveLastExecutionDate(String executionDate) throws DatabaseException {
        java.util.Map<String, Object> data = new java.util.HashMap<>();
        data.put("executionDate", executionDate);
        createDocument(data, FirestoreCollections.PARAMS.getValue(), "last_execution");
    }

    @CacheResult(cacheName = "params-cache")
    public String getLastExecutionDate() throws DatabaseException {
        DocumentSnapshot document = awaitFuture(firestore.collection(FirestoreCollections.PARAMS.getValue())
                .document("last_execution")
                .get());
        if (document.exists()) {
            return document.getString("executionDate");
        }
        return null;
    }
}
