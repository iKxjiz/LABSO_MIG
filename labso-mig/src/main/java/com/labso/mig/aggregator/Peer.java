package com.labso.mig.aggregator;

// Nodo sensore registrato presso l'aggregatore.
public class Peer {
    private final String id; 
    private String ip; 
    private int port; 
    private boolean availability = true;  
    private boolean tokenTaken = false; 

    Peer(String id, String ip, int port){
        this.id = id; 
        this.ip = ip; 
        this.port = port; 
    }

    // Getters 
    public String getId() { return this.id;}

    public String getIp() {return this.ip;}

    public int getPort() {return this.port;}

    public boolean isAvailable() {return this.availability;}

    public boolean isTokenTaken() {return this.tokenTaken;} 

    // Setters
    void disconnect() {this.availability = false;}

    void reconnect(String ip, int port) {
        this.availability = true;
        this.ip = ip; 
        this.port = port; 
    }

    // Token di accesso: uno per peer, gestito dalla ResourceTable
    void takeToken() {this.tokenTaken = true;} 

    void releaseToken() {this.tokenTaken = false;}
}
