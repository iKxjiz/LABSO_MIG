package com.labso.mig.shared;

// Body della richiesta di registrazione: porta del PeerServer 
// e l'id che aveva in precedenza (che potrebbe non esserci). 
public record Registration(int port, String previousId) {}
