package com.labso.mig.aggregator;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner; 

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.labso.mig.shared.Message;
import com.labso.mig.shared.RequestType;
import com.labso.mig.shared.Status; 

public class ClientHandler implements Runnable {

    private final Socket socket; 
    private final ResourceTable table; 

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

                // Questa parte va ancora finita. 
                switch(type){
                    case QUIT -> {
                        out.println(Message.response(RequestType.QUIT, Status.OK, null).toJson());
                        loop = false; 
                    } 
                    default -> {
                        sendError(out, type, "da finire");
                    }
                }
            }
        } catch (IOException e){
            System.out.println("Connection error: " + e);
        }
        System.out.println(this.socket.getInetAddress() + " disconnected");
    }

    private void sendError(PrintWriter out, RequestType type, String message){
        JsonObject body = new JsonObject(); 
        body.addProperty("message", message);
        out.println(Message.response(type, Status.ERROR, body).toJson()); 
    }
    
}
