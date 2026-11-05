package com.labso.mig.aggregator;

import java.io.IOException;
import java.net.BindException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException; 

/** Punto di partenza dell'aggregatore: si avvia indicando la porta su cui restare in ascolto */
public class Aggregator {
    /** Apre la porta, avvia la console e crea un thread per ogni peer che si collega, finché non arriva quit */
    public static void main(String[] args){
        if (args.length != 1) {
            System.err.println("Usage: java Aggregator <port>");
            return; 
        }

        final int port; 
        try{
            port = Integer.parseInt(args[0]); 
        } catch (NumberFormatException e){
            System.err.println("Invalid port: " + args[0]); 
            return; 
        }
        
        try (ServerSocket serverSocket = new ServerSocket(port)){
            System.out.println("Listening on port: " + port);
            ResourceTable table = new ResourceTable(); 
            DownloadLog log = new DownloadLog();
            Thread console = new Thread(new AggregatorConsole(serverSocket, table, log)); 
            console.setDaemon(true);
            console.start(); 
            while (true) {
                Socket socket; 
                try {
                    socket = serverSocket.accept();
                } catch (SocketException e) {
                    if (serverSocket.isClosed()) {
                        System.out.println("Aggregator stopped");
                        break; 
                    }
                    throw e; 
                }
                AggregatorConsole.printAsync(socket.getInetAddress() + " connected");
                Thread clientHandler = new Thread(new ClientHandler(socket, table, log));
                clientHandler.setDaemon(true);
                clientHandler.start();
            }
        } catch (IllegalArgumentException e){
            System.err.println("Port out of range: " + port); 
        } catch (BindException e) {
            System.err.println("Port " + port + " already in use"); 
        } catch (IOException e) {
            System.err.println("IOException caught: " + e);
        }
    } 
}