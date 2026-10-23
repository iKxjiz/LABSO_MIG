package com.labso.mig.shared; 

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;

/** Messaggio scambiato tra client e aggregatore, una riga JSON */
public class Message {
    /** Un solo Gson per tutti i messaggi, senza pretty printing: ogni messaggio sta su una riga */ 
    private static final Gson GSON = new Gson(); 
    /** Tipo della richiesta, lo stesso anche nella risposta */
    private final RequestType requestType;
    /** Esito, solo nelle risposte */
    private final Status status; 
    /** Contenuto del messaggio già in JSON, null se non c'è */
    private final JsonElement requestBody; 

    /** Usato solo dai metodi qui sotto: converte il body in JSON se c'è */
    private Message(RequestType requestType, Status status, Object body){
        this.requestType = requestType; 
        this.status = status; 
        if (body == null){
            this.requestBody = null; 
        } else {
            this.requestBody = GSON.toJsonTree(body); 
        }
    }

    /** Richiesta del client: niente status */
    public static Message request(RequestType requestType, Object requestBody){
        return new Message(requestType, null, requestBody); 
    }

    /** Richiesta del client senza body */
    public static Message request(RequestType requestType) {
        return new Message(requestType, null, null);
    }

    /** Risposta dell'aggregatore: stesso tipo della richiesta più l'esito */
    public static Message response(RequestType requestType, Status status, Object requestBody){
        return new Message(requestType, status, requestBody); 
    }

    /** Risposta dell'aggregatore senza body */
    public static Message response(RequestType requestType, Status status) {
        return new Message(requestType, status, null);
    }

    /** Converte il messaggio in una riga JSON da mandare sul socket */
    public String toJson() {
        return GSON.toJson(this); 
    }

    /** Legge una riga ricevuta: JsonParseException se non è un messaggio valido o è vuota */
    public static Message fromJson(String line){
        Message message = GSON.fromJson(line, Message.class); 
        if (message == null){
            throw new JsonParseException("Empty message"); 
        }
        return message; 
    }

    /** Tipo del messaggio: null se il tipo ricevuto non è tra quelli conosciuti */
    public RequestType getRequestType() { return this.requestType;}

    /** Esito della risposta: null nelle richieste */
    public Status getStatus() { return this.status;}

    /** Converte il body nel tipo richiesto: null se manca, JsonParseException se non corrisponde */
    public <T> T getBody(Class<T> type) {
        return GSON.fromJson(requestBody, type); 
    }
}
