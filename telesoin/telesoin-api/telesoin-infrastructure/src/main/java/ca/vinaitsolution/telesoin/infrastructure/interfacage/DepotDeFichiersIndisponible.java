package ca.vinaitsolution.telesoin.infrastructure.interfacage;

import ca.vinaitsolution.telesoin.domain.interfacage.DepotDeFichiers;

/** Aucun serveur de dépôt configuré : un lot reste en erreur, conservé, et se redépose une fois le serveur indiqué. */
public class DepotDeFichiersIndisponible implements DepotDeFichiers {

    @Override
    public void deposer(String nom, byte[] contenu) {
        throw new IllegalStateException("Aucun serveur de dépôt n'est configuré pour I-CLSC.");
    }
}
