package com.labso.mig.aggregator;

// Nodo sensore registrato presso l'aggregatore.
public class Peer {
    private final String id; 
    private String ip; 
    private int port; 
    private boolean availability = true;  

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

    // Setters
    void disconnect() {this.availability = false;}

    void reconnect(String ip, int port) {
        this.availability = true;
        this.ip = ip; 
        this.port = port; 
    }
}
