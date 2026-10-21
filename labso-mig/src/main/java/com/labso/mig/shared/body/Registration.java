package com.labso.mig.shared.body;

/** Body della registrazione: porta del PeerServer e id precedente (facoltativo) */
public record Registration(int port, String previousId) {

    /** Registrazione con la sola porta, senza id precedente */
    public Registration(int port) {
        this(port, null);
    }
}