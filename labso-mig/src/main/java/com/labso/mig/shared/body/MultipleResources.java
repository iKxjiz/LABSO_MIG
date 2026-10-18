package com.labso.mig.shared.body;

import java.util.Set;

//Set di risorse multiple, utile per comunicazione iniziale del Peer
public record MultipleResources(Set<String> resources) {

}
