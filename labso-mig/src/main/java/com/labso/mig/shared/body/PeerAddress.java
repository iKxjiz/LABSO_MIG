package com.labso.mig.shared.body;

/** Indirizzo di un peer (id, ip e porta del suo server), usato nel download e in LIST_PEERS */
public record PeerAddress(String id, String ip, int port) {}