package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.UUID;

/**
 * Une destruction décidée par l'établissement lui-même et approuvée par une personne autre que celle
 * qui l'a proposée — l'épuration selon son calendrier de conservation (Devis 16.19, ADR-0036).
 *
 * <p>Le moteur de destruction n'en exécute aucune autre sans instruction consignée : seule une
 * approbation lui ouvre la destruction d'un usager, et seulement des usagers qu'elle vise.
 */
public interface DestructionApprouvee {

    IdentifiantEtablissement etablissement();

    /** Le compte qui a approuvé; il exécute la destruction et la signe au journal d'effacement. */
    String approuveePar();

    Instant approuveeA();

    /** Ce qui tient lieu d'instruction de l'organisme : la décision, sa référence et qui l'a prise. */
    String donneePar();

    /** Vrai si l'approbation vise la destruction de cet usager. */
    boolean vise(UUID usager);
}
