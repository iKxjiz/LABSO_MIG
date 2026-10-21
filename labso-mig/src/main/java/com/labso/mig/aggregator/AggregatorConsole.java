package com.labso.mig.aggregator;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry; 
import java.util.Scanner;

/** Console dell'aggregatore: legge i comandi da tastiera in un thread separato */
public class AggregatorConsole implements Runnable {
    /** Serve a quit per fermare il ciclo di accept del main */
    private final ServerSocket serverSocket; 
    /** La stessa tabella usata dai ClientHandler, da cui listdata legge le rilevazioni */
    private final ResourceTable table; 

    /** Riceve il server da chiudere con quit e la tabella da mostrare con listdata */
    AggregatorConsole(ServerSocket serverSocket, ResourceTable table){
        this.serverSocket = serverSocket; 
        this.table = table; 
    }

    /** Legge i comandi da tastiera finché non arriva quit o la fine dell'input */
    @Override 
    public void run(){
        Scanner in = new Scanner(System.in); 
        System.out.print("> ");
        while(in.hasNextLine()){
            String command = in.nextLine().trim();
            switch (command) {
                case "listdata" -> {
                    printListData(); 
                }
                case "quit" -> {
                    quit(); 
                    return; 
                }
                case "" -> {

                }
                default -> {
                    System.out.println("Unknown command: " + command);
                }
            } 
            System.out.print("> ");
        }
        System.out.println("\nConsole closed");
    }

    /** Stampa le rilevazioni della rete con i peer disponibili che le possiedono */
    private void printListData(){
        Map<String, List<String>> data = table.listData(); 
        StringBuilder output = new StringBuilder("Resources:\n"); 
        for (Entry<String, List<String>> e : data.entrySet()){
            output.append("- ").append(e.getKey()).append(": "); 
            output.append(String.join(", ", e.getValue())).append("\n");  
        }
        System.out.print(output);
    }

    /** Chiude il ServerSocket: l'accept del main si sblocca e l'aggregatore si ferma */
    private void quit(){
        try {
            serverSocket.close();
        } catch(IOException e) {
            System.out.println("Error while closing the server: " + e);
        }
    }

}
