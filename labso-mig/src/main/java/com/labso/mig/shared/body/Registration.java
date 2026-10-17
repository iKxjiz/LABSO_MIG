package com.labso.mig.shared.body;

// Body della registrazione: porta del PeerServer e id precedente (facoltativo)
public record Registration(int port, String previousId) {

    // Registrazione senza id precedente (primo avvio)
    public Registration(int port) {
        this(port, null);
    }
}