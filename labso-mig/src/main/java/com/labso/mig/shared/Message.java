package com.labso.mig.shared; 

import com.google.gson.JsonElement;

// Messaggio scambiato tra client e aggregatore, una riga JSON
public class Message {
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

    public RequestType getRequestType() { return this.requestType;}

    public Status getStatus() { return this.status;}

    public JsonElement getRequestBody() { return this.requestBody;}
}
