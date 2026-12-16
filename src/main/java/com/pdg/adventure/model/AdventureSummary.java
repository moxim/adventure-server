package com.pdg.adventure.model;

/**
 * What a list of adventures shows of one, read without loading the adventure. Never saved.
 *
 * @param startable whether a run can begin, see {@link AdventureData#hasStartLocation()}
 */
public record AdventureSummary(String id, String title, String notes, boolean startable) {
}
