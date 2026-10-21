package com.labso.mig.aggregator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.TreeMap;

import com.labso.mig.shared.body.PeerAddress; 

/** Tabella condivisa dell'aggregatore: peer registrati e chi possiede quali rilevazioni */
public class ResourceTable {
    /** Per ogni rilevazione, i peer che la possiedono */
    private final Map<String, LinkedHashSet<Peer>> resources = new HashMap<>(); 
    /** Tutti i peer registrati, anche quelli disconnessi */
    private final Map<String, Peer> peers = new HashMap<>(); 
    private int nextId = 1;
    
    /** Registra un peer (o lo riconnette con il suo vecchio id) e restituisce l'id */
    public synchronized String registerPeer(String previousId, String ip, int port){
        if (previousId != null) {
            Peer known = peers.get(previousId); 
            if (known != null && !known.isAvailable()){
                known.reconnect(ip, port); 
                notifyAll(); 
                return previousId; 
            }

            if (known == null && isValidId(previousId)){
                int n = peerNumber(previousId); 
                nextId = Math.max(nextId, n + 1); 
                peers.put(previousId, new Peer(previousId, ip, port)); 
                return previousId; 
            }
        }

        String id = "PEER_" + nextId++; 
        peers.put(id, new Peer(id, ip, port)); 
        return id;     
    }

    /** Aggiunge una rilevazione a un peer: false se ce l'aveva già */
    public synchronized boolean addResource(String peerId, String resourceName){
        Peer peer = peers.get(peerId); 
        if (peer == null){
            throw new IllegalArgumentException("Unregistered peer: " + peerId);
        } 

        LinkedHashSet<Peer> holders = resources.get(resourceName); 
        if (holders == null){
            holders = new LinkedHashSet<>();
            resources.put(resourceName, holders); 
        }
        boolean added = holders.add(peer);
        notifyAll();  
        return added; 
    }

    /** Aggiunge tutte le rilevazioni del peer insieme (i nomi arrivano già controllati) */
    public synchronized void addResources(String peerId, Set<String> names){ 
        if (peers.get(peerId) == null){
            throw new IllegalArgumentException("Unregistered peer: " + peerId); 
        }
        for (String name : names){
                addResource(peerId, name); 
        }
    }

    /** Segna il peer come non disponibile, le sue rilevazioni restano */
    public synchronized void disconnect(String peerId){
        Peer peer = peers.get(peerId); 
        if (peer == null) {
            throw new IllegalArgumentException("Unregistered peer: " + peerId);
        }
        peer.disconnect(); 
        notifyAll();
    }

    /** Copia delle rilevazioni con i peer disponibili che le possiedono */
    public synchronized Map<String, List<String>> listData() {
        Map<String, List<String>> listdata = new TreeMap<>(); 

        for (Entry<String,LinkedHashSet<Peer>> e : resources.entrySet()){
            List<String> availablePeers = new ArrayList<>(); 
            String resourceName = e.getKey(); 
            LinkedHashSet<Peer> resourcePeers = e.getValue(); 
            
            for (Peer peer : resourcePeers) {
                if (peer.isAvailable()){
                    availablePeers.add(peer.getId());
                } 
            }
            
            if (!availablePeers.isEmpty()){
                listdata.put(resourceName, availablePeers); 
            }
        }

        return listdata; 
    }

    /** Assegna a turno il token di un peer che ha la rilevazione:
     * aspetta se sono tutti occupati, null se nessun peer disponibile la possiede */
    public synchronized PeerAddress acquireToken(String peerId, String resourceName) throws InterruptedException{
        if (peers.get(peerId) == null){
            throw new IllegalArgumentException("Unregistered peer: " + peerId); 
        }

        while (true){
            LinkedHashSet<Peer> holders = resources.get(resourceName); 
            if (holders == null){
                return null; 
            }

            boolean someoneAvailable = false; 
            Peer target = null; 
            for (Peer peer : holders){
                if (!peer.isAvailable() || peer.getId().equals(peerId)){
                    // Disconnesso o è chi chiede
                    continue; 
                }
                someoneAvailable = true; 
                if (!peer.isTokenTaken()){
                    target = peer; 
                    break; 
                }
            }

            if (target != null){
                target.takeToken();
                holders.remove(target);
                holders.add(target); 
                return new PeerAddress(target.getId(), target.getIp(), target.getPort()); 
            }

            if(!someoneAvailable){
                return null; 
            }
            // Tutti occupati: rilascio il lock e aspetto
            wait(); 
        }
    }

    /** Rilascia il token del peer e sveglia chi aspetta */
    public synchronized void releaseToken(String peerId){
        Peer peer = peers.get(peerId); 
        if (peer == null){
            throw new IllegalArgumentException("Unregistered peer: " + peerId); 
        }
        peer.releaseToken();
        notifyAll(); 
    }

    /** Toglie il peer dai possessori dopo un download fallito: false se non c'era */
    public synchronized boolean removeEntry(String peerId, String resourceName){
        Peer peer = peers.get(peerId);
        if (peer == null){
            throw new IllegalArgumentException("Unregistered peer: " + peerId); 
        }
        
        LinkedHashSet<Peer> holders = resources.get(resourceName); 
        if (holders == null){
            return false; 
        }

        boolean removed = holders.remove(peer);  

        if(holders.isEmpty()){
            resources.remove(resourceName); 
        }
        notifyAll();
        return removed;
    }

    /** Gli altri peer connessi, ordinati per id; lista vuota se non ce ne sono */
    public synchronized List<PeerAddress> listPeers(String peerId){
        if (peers.get(peerId) == null){
            throw new IllegalArgumentException("Unregistered peer: " + peerId); 
        }
        
        List<PeerAddress> activePeers = new ArrayList<>(); 
        for (Peer p : peers.values()){
            if (p.getId().equals(peerId) || !p.isAvailable()){
                continue; 
            }
            activePeers.add(new PeerAddress(p.getId(), p.getIp(), p.getPort())); 
        }
        activePeers.sort(Comparator.comparingInt(peerAddress -> peerNumber(peerAddress.id())));
        return activePeers; 
    }

    /** Controlla che l'id sia PEER_ seguito da un numero */
    private static boolean isValidId(String id) {
       return id.matches("PEER_\\d{1,9}");
    }

    /** Ricava il numero dall'id*/
    private static int peerNumber(String peerId){ 
        return Integer.parseInt(peerId.substring("PEER_".length())); 
    }

}
