package com.labso.mig.client;

import java.net.Socket;

public class Client {
    public static void main(String[] args) {
        if (args.length < 2) {
            System.err.println("Usage: java Client <host> <port>");
            return;
        }

        String host = args[0];
        int port = Integer.parseInt(args[1]);

        DataHandler dataHandler = new DataHandler();

        try {
            Socket socket = new Socket(host, port);
            System.out.println("Connected to server");
            
            Thread inputHandler = new Thread(new InputHandler(socket, dataHandler));
            Thread aggregatorReceiver = new Thread(new AggregatorReceiver(socket, inputHandler, dataHandler));

            inputHandler.start();
            aggregatorReceiver.start();

            try {
                inputHandler.join();
                socket.close();
                System.out.println("Socket closed.");
            } catch (InterruptedException e) {
                return;
            }

        } catch (Exception e) {
            System.err.println("Error while connecting to Aggregator: " + e);
            e.printStackTrace();
        }
    }
}
