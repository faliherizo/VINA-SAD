package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.Map;
import java.util.Set;

/**
 * Port de lecture de ce que la tournée emporte des usagers visités (critères 6.4 et 16.11 du Devis,
 * ADR-0050) : registre (nom), fiche (adresse du lieu de prestation), consignes de sécurité en vigueur et
 * plans en vigueur, lus par les ports de leurs modules. Un usager inconnu est absent de la table.
 */
@FunctionalInterface
public interface DossiersAVisiter {

    Map<IdentifiantUsager, DossierDeTournee> dossiers(ContexteAutorisation contexte, Set<IdentifiantUsager> usagers);
}
