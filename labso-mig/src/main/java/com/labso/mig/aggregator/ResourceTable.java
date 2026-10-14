package com.labso.mig.aggregator;

import java.util.HashMap;
import java.util.LinkedHashSet; 
import java.util.Map; 

public class ResourceTable {
    private final Map<String, LinkedHashSet<Peer>> resources = new HashMap<>(); 
    private final Map<String, Peer> peers = new HashMap<>(); 
    private int nextId = 1;
    
    public synchronized String registerPeer(String previousId, String ip, int port){
        if (previousId != null) {
            Peer known = peers.get(previousId); 
            if (known != null && !known.isAvailable()){
                known.reconnect(ip, port); 
                return previousId; 
            }

            if (known == null && isValidId(previousId)){
                int n = Integer.parseInt(previousId.substring("PEER_".length()));
                nextId = Math.max(nextId, n + 1); 
                peers.put(previousId, new Peer(previousId, ip, port)); 
                return previousId; 
            }
        }

        String id = "PEER_" + nextId++; 
        peers.put(id, new Peer(id, ip, port)); 
        return id;     
    }

    public synchronized boolean addResource(String peerId, String resourceName){
        Peer peer = peers.get(peerId); 
        if (peer == null){
            throw new IllegalArgumentException("Peer non registrato: " + peerId);
        } 

        LinkedHashSet<Peer> holders = resources.get(resourceName); 
        if (holders == null){
            holders = new LinkedHashSet<>();
            resources.put(resourceName, holders); 
        }
        return holders.add(peer); 
    }

    public synchronized void disconnect(String peerId){
        Peer peer = peers.get(peerId); 
        if (peer == null) {
            throw new IllegalArgumentException("Peer non registrato: " + peerId);
        }
        peer.disconnect(); 
    }

    private static boolean isValidId(String id) {
       return id.matches("PEER_\\d{1,9}");
    }

}
