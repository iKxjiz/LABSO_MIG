package com.labso.mig.aggregator;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner; 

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
                String request = in.nextLine();
                String[] command = request.split("\\s+", 2); 

                switch(command[0]){
                    case "listdata" -> {
                        out.println("listdata requested from " + socket.getInetAddress()); 
                    }
                    case "add" -> {
                        out.println("add requested from" + socket.getInetAddress()); 
                    }
                    case "quit" -> {
                        out.println(request);
                        loop = false; 
                    }
                    default -> {
                        out.println("Unknown command : " + request);
                    }
                }
            }
        } catch (IOException e){
            System.out.println("Connection error: " + e);
        }
        System.out.println(this.socket.getInetAddress() + " disconnected");
    }
    
}
