package com.labso.mig.shared;

// Tipo di messaggio scambiato tra client e aggregatore
public enum RequestType {
    PEER_INITIALIZATION, // Registrazione del peer all'aggregatore
    ADD_RESOURCE, // Il peer aggiunge una nuova rilevazione
    ADD_RESOURCES, // Il peer aggiunge tutte le rilevazioni possedute
    LIST_DATA, // Rilevazioni presenti sulla rete
    LIST_PEERS, // Altri peer connessi
    DOWNLOAD_REQUEST, // Chiede da quale peer scaricare una rilevazione
    DOWNLOAD_FAILED, // Download fallito, serve un altro peer
    DOWNLOAD_DONE, // Download riuscito, il token si rilascia
    QUIT // Il peer si disconnette
}