package com.labso.mig.shared; 

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;

// Messaggio scambiato tra client e aggregatore, una riga JSON
public class Message {
    // Questo è un unico Gson per tutti i messaggi senza alcun pretty printing 
    // ed è un messaggio per riga. 
    private static final Gson GSON = new Gson(); 
    private final RequestType requestType;
    private final Status status; 
    private final JsonElement requestBody; 

    private Message(RequestType requestType, Status status, Object body){
        this.requestType = requestType; 
        this.status = status; 
        if (body == null){
            this.requestBody = null; 
        } else {
            this.requestBody = GSON.toJsonTree(body); 
        }
    }

    // Richiesta del client: niente status
    public static Message request(RequestType requestType, Object requestBody){
        return new Message(requestType, null, requestBody); 
    }

    // Richieste dal client: no status, no body
    public static Message request(RequestType requestType) {
        return new Message(requestType, null, null);
    }

    // Risposta dell'aggregatore: stesso tipo della richiesta più l'esito
    public static Message response(RequestType requestType, Status status, Object requestBody){
        return new Message(requestType, status, requestBody); 
    }

    // Risposte dell'aggregatore: no body
    public static Message response(RequestType requestType, Status status) {
        return new Message(requestType, status, null);
    }

    // Converte il messaggio in una riga JSON da mandare sul socket 
    public String toJson() {
        return GSON.toJson(this); 
    }

    // Legge una riga ricevuta e lancia una eccezione se non è un messaggio valido
    public static Message fromJson(String line){
        Message message = GSON.fromJson(line, Message.class); 
        if (message == null){
            throw new JsonParseException("Empty message"); 
        }
        return message; 
    }

    public RequestType getRequestType() { return this.requestType;}

    public Status getStatus() { return this.status;}

    // Converte il body nel tipo richiesto, null se invece manca e eccezione se invece 
    // non corrisponde
    public <T> T getBody(Class<T> type) {
        return GSON.fromJson(requestBody, type); 
    }
}
