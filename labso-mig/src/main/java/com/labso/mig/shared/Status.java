package com.labso.mig.shared; 

// Esito di una risposta dell'aggregatore
public enum Status {
    OK, // Richiesta eseguita
    ALREADY_PRESENT, // La rilevazione era già registrata per quel peer
    NOT_AVAILABLE, // Nessun peer può fornire la rilevazione
    ERROR // Richiesta non valida o errore interno 
}
