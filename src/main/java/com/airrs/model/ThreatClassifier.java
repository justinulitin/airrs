package com.airrs.model;

import java.util.List;

/**
 * Separates report severity assessment from the report data and its consumers.
 */
public interface ThreatClassifier {

    ThreatLevel classify(Report report);

    List<String> explain(Report report);
}
