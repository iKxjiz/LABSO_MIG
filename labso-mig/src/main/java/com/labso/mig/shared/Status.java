package com.labso.mig.shared;

/** Esito di una risposta dell'aggregatore */
public enum Status {
    /** Richiesta eseguita */
    OK,
    /** La rilevazione era già registrata per quel peer */
    ALREADY_PRESENT,
    /** Nessun peer disponibile può fornire la rilevazione */
    NOT_AVAILABLE,
    /** Richiesta non valida o errore interno: il motivo è nel body */
    ERROR
}