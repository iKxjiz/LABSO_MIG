package com.labso.mig.aggregator;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.time.LocalTime;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

import com.google.gson.JsonParseException;
import com.labso.mig.shared.Message;
import com.labso.mig.shared.RequestType;
import com.labso.mig.shared.Status;
import com.labso.mig.shared.body.AssignedId;
import com.labso.mig.shared.body.DownloadSource;
import com.labso.mig.shared.body.ErrorBody;
import com.labso.mig.shared.body.PeerAddress;
import com.labso.mig.shared.body.PeerList;
import com.labso.mig.shared.body.Registration;
import com.labso.mig.shared.body.RemoteResources;
import com.labso.mig.shared.body.ResourceName;
import com.labso.mig.shared.body.ResourceNames;

/** Sessione di un peer collegato, in un thread a parte: legge le sue richieste e risponde una alla volta */
public class ClientHandler implements Runnable {

    private final Socket socket; 
    private final ResourceTable table; 
    /** Id del peer di questa sessione, null finché non si registra */
    private String peerId = null;
    /** Peer di cui questa sessione ha il token, null se non c'è un download in corso */
    private PeerAddress tokenPeer = null;
    /** Rilevazione del download in corso, null se non ce n'è uno */
    private String tokenResource = null; 
    private final DownloadLog log;
    // Campo di sessione per tracciare l'ora della richiesta
    private LocalTime tokenTime = null;


    /** Riceve la connessione del peer e la tabella condivisa */
    public ClientHandler(Socket socket, ResourceTable table, DownloadLog log){
        this.socket = socket; 
        this.table = table; 
        this.log = log;
    } 

    /** Risponde alle richieste del peer finché non arriva QUIT o cade la connessione;
     * alla fine libera il token e segna il peer come disconnesso */
    @Override 
    public void run(){
        try (
            Scanner in = new Scanner(this.socket.getInputStream()); 
            PrintWriter out = new PrintWriter(this.socket.getOutputStream(), true)
        )
        {
            boolean loop = true; 
            while (loop && in.hasNextLine()) {
                String line = in.nextLine();
                 
                Message request; 
                try {
                    request = Message.fromJson(line);

                } catch (JsonParseException e) {
                    sendError(out, null, "Malformed message"); 
                    continue; 
                }

                RequestType type = request.getRequestType();
                if (type == null){
                    sendError(out, null, "Unknown request type"); 
                    continue; 
                } 

                // Prima di registrarsi si può solo fare PEER_INITIALIZATION o QUIT
                if (peerId == null && type != RequestType.PEER_INITIALIZATION && type != RequestType.QUIT){
                    sendError(out, type, "Peer not registered"); 
                    continue; 
                } 

                try {
                    switch(type){
                        case PEER_INITIALIZATION -> {
                            handleRegistration(request, out); 
                        }
                        case ADD_RESOURCE -> {
                            handleAddResource(request, out); 
                        }
                        case ADD_RESOURCES -> {
                            handleAddResources(request, out); 
                        }
                        case LIST_DATA -> {
                            handleListData(out); 
                        }
                        case LIST_PEERS -> {
                            handleListPeers(out);
                        }
                        case DOWNLOAD_REQUEST -> {
                            handleDownloadRequest(request, out); 
                        }
                        case DOWNLOAD_FAILED -> {
                            handleDownloadFailed(out); 
                        }
                        case DOWNLOAD_DONE -> {
                            handleDownloadDone(out); 
                        }
                        case QUIT -> {
                            if (peerId != null) {
                                table.disconnect(peerId);
                            }
                            out.println(Message.response(RequestType.QUIT, Status.OK).toJson());
                            loop = false; 
                        }
                        default -> {
                            sendError(out, type, "Unsupported request type");
                        }
                    }
                } catch (IllegalArgumentException e){
                    // Errore interno della tabella: lo segnaliamo e la sessione continua
                    AggregatorConsole.printAsync("Internal error: " + e); 
                    sendError(out, type, "Internal error"); 
                }
            }
        } catch (IOException e){
            AggregatorConsole.printAsync("Connection error: " + e);
        } finally {
            if (tokenPeer != null){
                log.add(new DownloadRecord(tokenTime, tokenResource, tokenPeer.id(), peerId, DownloadOutcome.INTERRUPTED));
                table.releaseToken(tokenPeer.id());
            }
            if (peerId != null){
                table.disconnect(peerId);
            }
        }
        AggregatorConsole.printAsync(this.socket.getInetAddress() + " disconnected");
    }

    /** Registra il peer della sessione e gli comunica il suo id */
    private void handleRegistration(Message request, PrintWriter out){
        RequestType type = RequestType.PEER_INITIALIZATION;
        
        if (peerId != null){
            sendError(out, type, "Peer already registered"); 
            return; 
        }

        Registration body; 
        try {
            body = request.getBody(Registration.class); 
        } catch (JsonParseException e) {
            sendError(out, type, "Malformed registration"); 
            return; 
        }

        if (body == null || body.port() < 1 || body.port() > 65535){
            sendError(out, type, "Invalid registration"); 
            return; 
        }

        String ip = resolvePeerIp(); 
        peerId = table.registerPeer(body.previousId(), ip, body.port());
        out.println(Message.response(type, Status.OK, new AssignedId(peerId)).toJson()); 
    }

    /** Restituisce l'IP del peer; se è in loopback, cerca l'IP reale della macchina sulla LAN */
    private String resolvePeerIp() {
        InetAddress clientAddr = socket.getInetAddress();
        if (!clientAddr.isLoopbackAddress()) {
            return clientAddr.getHostAddress();
        }
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface iface = interfaces.nextElement();
                if (!iface.isUp() || iface.isLoopback() || iface.isVirtual()) {
                    continue;
                }
                Enumeration<InetAddress> addresses = iface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    // Seleziona il primo indirizzo IPv4 locale (es. 192.168.x.x, 10.x.x.x)
                    if (addr instanceof Inet4Address && addr.isSiteLocalAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
            return InetAddress.getLocalHost().getHostAddress();
        } catch ( Exception e ) {
            // Fallback in caso non ci siano interfacce di rete attive
            return clientAddr.getHostAddress();
        }
    }

    /** Aggiunge una rilevazione del peer: ALREADY_PRESENT se ce l'aveva già */
    private void handleAddResource(Message request, PrintWriter out){
        RequestType type = RequestType.ADD_RESOURCE; 
        ResourceName body; 
        try{
            body = request.getBody(ResourceName.class);
        } catch (JsonParseException e) {
            sendError(out, type, "Malformed resource"); 
            return; 
        }

        if (body == null || body.name() == null || !body.name().matches("\\S+")){
            sendError(out, type, "Invalid resource name"); 
            return; 
        }

        Status status; 
        if (table.addResource(peerId, body.name())) {
            status = Status.OK;
        } else {
            status = Status.ALREADY_PRESENT;
        }
        out.println(Message.response(type, status).toJson());
    }

    /** Aggiunge tutte le rilevazioni inviate all'avvio: ERROR se anche un solo nome non è valido */
    private void handleAddResources(Message request, PrintWriter out){
        RequestType type = RequestType.ADD_RESOURCES; 
        ResourceNames body;
        try{
            body = request.getBody(ResourceNames.class); 
        } catch (JsonParseException e) {
            sendError(out, type, "Malformed resources"); 
            return; 
        }
        if (body == null || body.names() == null){
            sendError(out, type, "Missing resource names"); 
            return; 
        }
        for (String name : body.names()) {
            if (name == null || !name.matches("\\S+")){
                sendError(out, type, "Invalid resource name"); 
                return; 
            }
        }
        table.addResources(peerId, body.names());
        out.println(Message.response(type, Status.OK).toJson());
    }

    /** Elenca le rilevazioni della rete con i peer disponibili che le possiedono */
    private void handleListData(PrintWriter out){
        Map<String, List<String>> resources = table.listData(); 
        out.println(Message.response(RequestType.LIST_DATA, Status.OK, new RemoteResources(resources)).toJson());
    }

    /** Elenca gli altri peer connessi (escluso chi chiede) */
    private void handleListPeers(PrintWriter out){
        RequestType type = RequestType.LIST_PEERS;
    
        List<PeerAddress> peerList = table.listPeers(peerId);
        out.println(Message.response(type, Status.OK, new PeerList(peerList)).toJson());
    }

    /** Cerca un peer da cui scaricare la rilevazione e ne prende il token */
    private void handleDownloadRequest(Message request, PrintWriter out){
        RequestType type = RequestType.DOWNLOAD_REQUEST; 
        if(tokenPeer != null){
            sendError(out, type, "Download already in progress");
            return;
        } 
        ResourceName body; 
        try {
            body = request.getBody(ResourceName.class); 
        } catch (JsonParseException e) {
            sendError(out, type, "Malformed resource");
            return; 
        }
        if (body == null || body.name() == null || !body.name().matches("\\S+")){
            sendError(out, type, "Invalid resource name"); 
            return; 
        }
        proposePeer(type, body.name(), out); 
    }

    /** Download fallito: toglie il peer dai possessori, ne libera il token e ne propone un altro */
    private void handleDownloadFailed(PrintWriter out){
        RequestType type = RequestType.DOWNLOAD_FAILED; 
        if (tokenPeer == null){
            sendError(out, type, "No download in progress"); 
            return; 
        }
        String failedPeer = tokenPeer.id();
        String resourceName = tokenResource; 

        table.removeEntry(failedPeer, resourceName); 
        table.releaseToken(failedPeer);

        log.add(new DownloadRecord(tokenTime, tokenResource, tokenPeer.id(), peerId, DownloadOutcome.FAILED));

        tokenPeer = null; 
        tokenResource = null; 

        proposePeer(type, resourceName, out); 
    }
    
    /** Chiude un download riuscito: chi ha scaricato diventa possessore della rilevazione
     * e il token del peer sorgente viene rilasciato */
    private void handleDownloadDone(PrintWriter out){
        RequestType type = RequestType.DOWNLOAD_DONE; 
        if (tokenPeer == null){
            sendError(out, type, "No download in progress");
            return;  
        }
        table.addResource(peerId, tokenResource);
        table.releaseToken(tokenPeer.id());

        log.add(new DownloadRecord(tokenTime, tokenResource, tokenPeer.id(), peerId, DownloadOutcome.SUCCESS));

        tokenPeer = null; 
        tokenResource = null; 
        out.println(Message.response(type, Status.OK).toJson()); 
    }

    /** Prende il token di un peer che ha la rilevazione e risponde al client: se sono tutti 
     * occupati aspetta che uno si liberi, NOT_AVAILABLE se nessun peer disponibile ce l'ha */
    private void proposePeer(RequestType type, String resourceName, PrintWriter out){
        PeerAddress source; 
        try {
            source = table.acquireToken(peerId, resourceName); 
        } catch (InterruptedException e){
            Thread.currentThread().interrupt();
            sendError(out, type, "Internal error");
            return; 
        }
        if (source == null){
            out.println(Message.response(type, Status.NOT_AVAILABLE).toJson());
            return; 
        }
        tokenPeer = source; 
        tokenResource = resourceName; 
        tokenTime = LocalTime.now();

        out.println(Message.response(type, Status.OK, new DownloadSource(source)).toJson()); 
    }

    /** Manda una risposta ERROR con il motivo */
    private void sendError(PrintWriter out, RequestType type, String message){
        ErrorBody errorMsg = new ErrorBody(message);
        out.println(Message.response(type, Status.ERROR, errorMsg).toJson()); 
    }
    
}