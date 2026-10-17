package com.labso.mig.shared.body;

// Indirizzo di un peer (id, ip e porta del suo server), per download e listpeers
public record PeerAddress(String id, String ip, int port) {}