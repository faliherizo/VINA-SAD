package ca.vinaitsolution.telesoin.domain.plateforme;

import java.util.List;

/** FONC-S12 — port : les notes de livraison tenues dans le dépôt, en lecture seule. */
public interface DepotNotesDeLivraison {

    List<NoteDeLivraison> toutes();
}
