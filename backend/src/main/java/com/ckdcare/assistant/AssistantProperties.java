package com.ckdcare.assistant;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

/**
 * @param ingestOnStartup     load the guideline into the vector store when the store is empty
 * @param topK                number of guideline excerpts given to the model
 * @param similarityThreshold minimum similarity for an excerpt to be used
 * @param guideline           the guideline PDF
 * @param sourceId            metadata tag of the guideline chunks (lets re-indexing replace them)
 * @param sourceTitle         title shown with every citation
 * @param sourceUrl           public link to the guideline
 * @param protocolNotes       markdown notes on the hospital CKD-MBD protocol (the KDIGO 2024 CKD guideline refers
 *                            CKD-MBD questions to a separate guideline, so the flowchart notes are indexed as well)
 * @param protocolSourceId    metadata tag of the protocol-note chunks
 * @param protocolSourceTitle title shown with citations of the protocol notes
 */
@ConfigurationProperties("ckd.assistant")
public record AssistantProperties(
        boolean ingestOnStartup,
        int topK,
        double similarityThreshold,
        Resource guideline,
        String sourceId,
        String sourceTitle,
        String sourceUrl,
        Resource protocolNotes,
        String protocolSourceId,
        String protocolSourceTitle) {
}
