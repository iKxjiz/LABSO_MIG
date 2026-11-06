package com.labso.mig.client;

import java.net.ConnectException;
import java.net.Socket;

/**
 * Classe principale del client (nodo peer).
 * Gestisce la connessione con l'Aggregatore, avvia i thread di gestione dell'input,
 * di ricezione dei messaggi e del server P2P, coordinandone l'arresto.
 */
public class Client {
    /**
     * Avvia il client connettendosi all'Aggregatore specificato tramite indirizzo e porta.
     * Coordina l'inizializzazione e il ciclo di vita dei thread di supporto.
     * 
     * @param args argomenti passati da riga di comando (host e porta dell'Aggregatore).
     */
    public static void main(String[] args) {
        if (args.length < 2) {
            System.err.println("Usage: java Client <host> <port>");
            return;
        }

        String host = args[0];
        int port = Integer.parseInt(args[1]);

        try {
            Socket socket = new Socket(host, port);
            System.out.println("Connected to server");

            ThreadConfigurator threadConfigurator = new ThreadConfigurator(socket);
            
            Thread inputHandler = threadConfigurator.getInputHandler();
            //l'ordine non è casuale, deve esistere l'inputhandler per poterli configurare
            Thread peerServer = threadConfigurator.getPeerServer();
            Thread aggregatorReceiver = threadConfigurator.getAggregatorReceiver(inputHandler);

            inputHandler.start();
            peerServer.start();
            aggregatorReceiver.start();

            try {
                inputHandler.join();
                aggregatorReceiver.join();
                
                // Forza l'arresto del server P2P chiudendo il suo socket in ascolto
                threadConfigurator.stopPeerServer();
                peerServer.interrupt();
                peerServer.join();

                socket.close();
                System.out.println("Socket closed.");
            } catch (InterruptedException e) {
                return;
            }
        } catch (ConnectException e) {
            System.err.println("Error while connecting to Aggregator: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
        }
    }
}
