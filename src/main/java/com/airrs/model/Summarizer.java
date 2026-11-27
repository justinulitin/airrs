package com.airrs.model;

/**
 * Allows incident-cluster summaries to be provided independently of storage.
 */
public interface Summarizer {

    String summarize(IncidentCluster cluster);
}
