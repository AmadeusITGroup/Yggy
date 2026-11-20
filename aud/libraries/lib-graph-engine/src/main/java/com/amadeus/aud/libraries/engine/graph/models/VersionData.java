package com.amadeus.aud.libraries.engine.graph.models;

import java.util.List;

/// Per-version storage container holding denormalized graph data and pre-computed statistics.
public record VersionData(
    List<StoredEdge> edges, List<StoredNode> nodes, GraphStatistics statistics) {}
