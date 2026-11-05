package com.labso.mig.aggregator;

import java.time.LocalTime;

// Voce del log: ora della richiesta, rilevazione, peer sorgente, peer che scarica ed esito
public record DownloadRecord(LocalTime time, String resource, String from, String to, DownloadOutcome outcome) {}