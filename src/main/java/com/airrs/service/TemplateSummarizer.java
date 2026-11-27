package com.airrs.service;

import java.time.format.DateTimeFormatter;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.airrs.model.IncidentCluster;
import com.airrs.model.Report;
import com.airrs.model.Summarizer;
import com.airrs.model.ThreatLevel;

/**
 * Produces recurrence summaries from fixed text so no external or AI service is needed.
 */
@Service
public class TemplateSummarizer implements Summarizer {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final String TEMPLATE =
            "{n} {category} reports at {place} between {first} and {last}. Highest level: {level}.";

    @Override
    public String summarize(IncidentCluster cluster) {
        Objects.requireNonNull(cluster, "Incident cluster must not be null.");
        ThreatLevel highestLevel = cluster.getReports().stream()
                .map(Report::getThreatLevel)
                .max((left, right) -> Integer.compare(left.getValue(), right.getValue()))
                .orElse(ThreatLevel.LOW);

        return TEMPLATE
                .replace("{n}", Integer.toString(cluster.getReports().size()))
                .replace("{category}", cluster.getCategory().name())
                .replace("{place}", cluster.getPlace())
                .replace("{first}", cluster.getFirstSeen().format(DATE_FORMAT))
                .replace("{last}", cluster.getLastSeen().format(DATE_FORMAT))
                .replace("{level}", highestLevel.getLabel());
    }
}
