package com.labso.mig.shared.body;

import java.util.Set; 

// Body con i nomi di tutte le rilevazioni del peer (inviato all'avvio)
public record ResourceNames(Set<String> names) {}
