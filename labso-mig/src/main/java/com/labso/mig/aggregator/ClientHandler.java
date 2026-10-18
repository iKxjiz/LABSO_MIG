package com.labso.mig.aggregator;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.List;
import java.util.Scanner; 

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.labso.mig.shared.Message;
import com.labso.mig.shared.RequestType;
import com.labso.mig.shared.Status;
import com.labso.mig.shared.body.AssignedId;
import com.labso.mig.shared.body.PeerAddress;
import com.labso.mig.shared.body.PeerList;
import com.labso.mig.shared.body.Registration;
import com.labso.mig.shared.body.ResourceName; 

public class ClientHandler implements Runnable {

    private final Socket socket; 
    private final ResourceTable table; 
    private String peerId = null;

    public ClientHandler(Socket socket, ResourceTable table){
        this.socket = socket; 
        this.table = table; 
    } 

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

                // prima di registrarsi si può solo fare PEER_INITIALIZATION o QUIT
                if (peerId == null && type != RequestType.PEER_INITIALIZATION && type != RequestType.QUIT){
                    sendError(out, type, "Peer not registered"); 
                    continue; 
                } 

                // Questa parte va ancora finita. 
                switch(type){
                    case PEER_INITIALIZATION -> {
                        handleRegistration(request, out); 
                    }
                    case ADD_RESOURCE -> {
                        handleAddResource(request, out); 
                    }
                    case QUIT -> {
                        if (peerId != null) {
                            table.disconnect(peerId);
                        }
                        out.println(Message.response(RequestType.QUIT, Status.OK, null).toJson());
                        loop = false; 
                    }
                    case LIST_PEERS -> {
                        handleListPeers(out);
                    } 
                    default -> {
                        sendError(out, type, "da finire");
                    }
                }
            }
        } catch (IOException e){
            System.out.println("Connection error: " + e);
        } finally {
            if (peerId != null){
                table.disconnect(peerId);
            }
        }
        System.out.println(this.socket.getInetAddress() + " disconnected");
    }

    // Registra il peer della sessione e gli comunica il suo id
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

        String ip = socket.getInetAddress().getHostAddress(); 
        peerId = table.registerPeer(body.previousId(), ip, body.port());
        out.println(Message.response(type, Status.OK, new AssignedId(peerId)).toJson()); 
    }

    // Aggiunge una rilevazione del peer: ALREADY_PRESENT se ce l'aveva già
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
        out.println(Message.response(type, status, null).toJson());
    }

    // Ritorna la lista dei nodi sensori attivi
    private void handleListPeers(PrintWriter out) {
    RequestType type = RequestType.LIST_PEERS;
    
    List<PeerAddress> peerList = this.table.listPeers(this.peerId);
    
    PeerList responseBody = new PeerList(peerList);

    out.println(Message.response(type, Status.OK, responseBody).toJson());
    }

    // Manda una risposta ERROR con il motivo
    private void sendError(PrintWriter out, RequestType type, String message){
        JsonObject body = new JsonObject(); 
        body.addProperty("message", message);
        out.println(Message.response(type, Status.ERROR, body).toJson()); 
    }
    
}
