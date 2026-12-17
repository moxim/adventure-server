package com.pdg.adventure.server.storage.repository;

import org.springframework.data.mongodb.repository.Aggregation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

import com.pdg.adventure.model.AdventureData;
import com.pdg.adventure.model.AdventureSummary;

@Repository
public interface AdventureRepository extends MongoRepository<AdventureData, String> {

    /** Computes a summary in the database; "startable" follows {@link AdventureData#hasStartLocation()}. */
    String TO_SUMMARY = """
            { "$project": {
                "title": { "$ifNull": ["$title", ""] },
                "notes": { "$ifNull": ["$notes", ""] },
                "startable": { "$in": ["$currentLocationId", { "$map": {
                    "input": { "$objectToArray": { "$ifNull": ["$locationData", {}] } },
                    "in": "$$this.k" } }] } } }
            """;

    @Aggregation(TO_SUMMARY)
    List<AdventureSummary> findSummaries();

    @Aggregation({"{ \"$match\": { \"_id\": { \"$in\": ?0 } } }", TO_SUMMARY})
    List<AdventureSummary> findSummariesByIds(Collection<String> someIds);
}
