package com.labso.mig.shared; 

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;

// Messaggio scambiato tra client e aggregatore, una riga JSON
public class Message {
    private static final Gson GSON = new Gson(); 
    private final RequestType requestType;
    private final Status status; 
    private final JsonElement requestBody; 

    private Message(RequestType requestType, Status status, JsonElement requestBody){
        this.requestType = requestType; 
        this.status = status; 
        this.requestBody = requestBody; 
    }

    // Richiesta del client: niente status
    public static Message request(RequestType requestType, JsonElement requestBody){
        return new Message(requestType, null, requestBody); 
    }

    // Risposta dell'aggregatore: stesso tipo della richiesta più l'esito
    public static Message response(RequestType requestType, Status status, JsonElement requestBody){
        return new Message(requestType, status, requestBody); 
    }

    // Converte il messaggio in una riga JSON da mandare sul socket 
    public String toJson() {
        return GSON.toJson(this); 
    }

    // Legge una riga ricevuta
    public static Message fromJson(String line){
        Message message = GSON.fromJson(line, Message.class); 
        if (message == null){
            throw new JsonParseException("Empty message"); 
        }
        return message; 
    }

    public RequestType getRequestType() { return this.requestType;}

    public Status getStatus() { return this.status;}

    // Converte il body nel tipo richiesto e null se invece manca
    public <T> T getBody(Class<T> type) {
        return GSON.fromJson(requestBody, type); 
    }
}
