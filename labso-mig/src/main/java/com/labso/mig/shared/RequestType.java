package com.labso.mig.shared;

/** Tipo di messaggio scambiato tra client e aggregatore */
public enum RequestType {
    /** Registrazione del peer all'aggregatore */
    PEER_INITIALIZATION,
    /** Il peer aggiunge una nuova rilevazione */
    ADD_RESOURCE,
    /** Il peer comunica all'avvio tutte le rilevazioni che possiede */
    ADD_RESOURCES,
    /** Chiede le rilevazioni della rete con i peer che le possiedono */
    LIST_DATA,
    /** Chiede gli altri peer connessi */
    LIST_PEERS,
    /** Chiede da quale peer scaricare una rilevazione */
    DOWNLOAD_REQUEST,
    /** Download fallito: il peer non ha più la rilevazione, serve un altro peer */
    DOWNLOAD_FAILED,
    /** Download riuscito: si rilascia il token */
    DOWNLOAD_DONE,
    /** Il peer si disconnette */
    QUIT
}