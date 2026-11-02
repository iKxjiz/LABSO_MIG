package com.labso.mig.aggregator;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.format.DateTimeFormatter;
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
    
    private final DownloadLog log;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    /** Riceve il server da chiudere con quit e la tabella da mostrare con listdata */
    AggregatorConsole(ServerSocket serverSocket, ResourceTable table, DownloadLog log){
        this.serverSocket = serverSocket; 
        this.table = table; 
        this.log = log;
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
                case "log" -> {
                    printLog();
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

    // Stampa del log formattato
    private void printLog() {
    StringBuilder output = new StringBuilder("Downloads:\n");
        for (DownloadRecord r : log.list()) {
            output.append(r.time().format(TIME_FORMATTER)).append(" ")
                .append(r.resource()).append(" from: ")
                .append(r.from()).append(" to: ")
                .append(r.to()).append(" (")
                .append(r.outcome()).append(")\n");
        }
        System.out.print(output.toString());
    }

    // Chiude il ServerSocket: l'accept del main si sblocca e l'aggregatore si ferma
    private void quit(){
        try {
            serverSocket.close();
        } catch(IOException e) {
            System.out.println("Error while closing the server: " + e);
        }
    }

    /** Stampa un messaggio arrivato mentre la console aspetta un comando, poi ripropone il prompt */
    static void printAsync(String message){
        System.out.print("\n" + message + "\n> ");
    }
    
}
