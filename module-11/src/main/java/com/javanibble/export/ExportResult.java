package com.javanibble.export;

/**
 * What a paged export did: how many pages the server sent and how many customers they held.
 */
public record ExportResult(int pages, int customers) {
}
