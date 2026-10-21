package com.labso.mig.shared.body;

import java.util.Set;

/** Body con i nomi di tutte le rilevazioni del peer, inviato all'avvio con ADD_RESOURCES */
public record ResourceNames(Set<String> names) {}
