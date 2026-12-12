package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.a;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port des règles de consignation (critères 4.1 et 4.7; ADR-0229), joué sur chaque SGBD : en ajout seul,
 * la définition la plus récente de chaque type d'information fait foi, avec ses champs d'exercice; les règles se
 * rangent par nature puis par type d'information; rien ne franchit l'établissement.
 */
public interface ContratDesReglesDeConsignation extends DocumentationCliniqueDuContratJpa {

    DepotReglesDeConsignation depotDesReglesDeConsignation();

    private DepotReglesDeConsignation regles() {
        return sousLaPortee(DepotReglesDeConsignation.class, depotDesReglesDeConsignation());
    }

    private static RegleDeConsignation regle(IdentifiantEtablissement ici, NatureDeConsignation nature,
                                             String reference, Set<IdentifiantValeur> champs, int minutes) {
        return new RegleDeConsignation(ici, nature, reference, champs, minutes % 2 == 0,
                Optional.of(new SignatureDeVersion("pilote", a(minutes))));
    }

    private IdentifiantValeur champ(IdentifiantEtablissement ici) {
        return valeurDeReferentiel(ici, "champ-d-exercice", null);
    }

    @Test
    @DisplayName("règles : la définition la plus récente fait foi, ses champs et l'exigence de motif compris")
    default void laPlusRecenteFaitFoi() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantValeur infirmier = champ(ici);
        IdentifiantValeur social = champ(ici);
        regles().definir(regle(ici, NatureDeConsignation.TYPE_DE_NOTE, "SUIVI", Set.of(infirmier), 0));
        RegleDeConsignation retenue = regle(ici, NatureDeConsignation.TYPE_DE_NOTE, "SUIVI",
                Set.of(infirmier, social), 3);
        regles().definir(retenue);

        assertThat(regles().enVigueur(ici, NatureDeConsignation.TYPE_DE_NOTE, "SUIVI")).contains(retenue);
        assertThat(regles().enVigueur(ici)).containsExactly(retenue);
        assertThat(regles().enVigueur(ici, NatureDeConsignation.TYPE_DE_NOTE, "AUTRE")).isEmpty();
        assertThat(regles().enVigueur(ici, NatureDeConsignation.TYPE_DE_PLAN, "SUIVI")).isEmpty();
    }

    @Test
    @DisplayName("règles : rangées par nature puis par type d'information; une règle sans champ se relit sans champ")
    default void rangees() {
        IdentifiantEtablissement ici = etablissementNeuf();
        RegleDeConsignation pansement = regle(ici, NatureDeConsignation.FICHE_DE_FORMULAIRE, "PANSEMENT", Set.of(), 1);
        RegleDeConsignation ecg = regle(ici, NatureDeConsignation.FICHE_DE_FORMULAIRE, "ECG", Set.of(champ(ici)), 2);
        RegleDeConsignation allergies = regle(ici, NatureDeConsignation.ALLERGIE, "VOLET", Set.of(), 4);
        RegleDeConsignation note = regle(ici, NatureDeConsignation.TYPE_DE_NOTE, "SUIVI", Set.of(champ(ici)), 6);
        regles().definir(note);
        regles().definir(pansement);
        regles().definir(allergies);
        regles().definir(ecg);

        assertThat(regles().enVigueur(ici)).containsExactly(allergies, ecg, pansement, note);
    }

    @Test
    @DisplayName("règles : rien ne franchit l'établissement")
    default void rienNeFranchitLEtablissement() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        regles().definir(regle(ici, NatureDeConsignation.TYPE_DE_NOTE, "SUIVI", Set.of(champ(ici)), 0));

        assertThat(regles().enVigueur(ailleurs)).isEmpty();
        assertThat(regles().enVigueur(ailleurs, NatureDeConsignation.TYPE_DE_NOTE, "SUIVI")).isEmpty();
    }
}
