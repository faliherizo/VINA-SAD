package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.tache.NoteDeRealisation;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des tâches à voir (US-632), joué sur chaque SGBD : la première ouverture d'une tâche par une personne se
 * consigne une fois; le compte « à voir » est celui des tâches ouvertes sans consultation à son nom; rien ne franchit
 * l'établissement.
 */
public interface ContratDesTachesAVoir extends BaseDuContratJpa {

    DefinitionDeCycleDeVie PAR_DEFAUT = DefinitionDeCycleDeVie.publier(
            CycleDeVieDesTaches.DECLARATION, CycleDeVieDesTaches.DECLARATION.parDefaut(),
            new DefinitionDeCycleDeVie.Publication(1, "plateforme", Instant.EPOCH, permission -> true));

    /** Le dépôt de l'application démarrée. */
    DepotTaches depotDesTaches();

    private DepotTaches depot() {
        return sousLaPortee(DepotTaches.class, depotDesTaches());
    }

    private static ContexteAutorisation personne(String qui, IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation(qui, etablissement, Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    private static Instant maintenant() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private Tache ouverte(IdentifiantEtablissement etablissement) {
        Tache tache = Tache.ouvrir(new Tache.Ouverture(new IdentifiantUsager(UUID.randomUUID()), etablissement,
                "Rappeler pour la saturation", maintenant().plus(1, ChronoUnit.DAYS), "inf.tremblay", null,
                OrigineTache.MANUELLE, null, "inf.tremblay"), PAR_DEFAUT, maintenant());
        depot().enregistrer(tache);
        return tache;
    }

    private long aVoir(ContexteAutorisation contexte) {
        return depot().compteurs(contexte, PorteeDeLecture.toutLEtablissement()).aVoir();
    }

    @Test
    @DisplayName("ouvrir une tâche la retire du compte de la personne, une fois pour toutes, et d'elle seule")
    default void premiereOuvertureSeulement() {
        IdentifiantEtablissement ici = etablissementNeuf();
        ContexteAutorisation julie = personne("inf.julie", ici);
        ContexteAutorisation marc = personne("inf.marc", ici);
        Tache une = ouverte(ici);
        Tache autre = ouverte(ici);
        assertThat(aVoir(julie)).isEqualTo(2);

        depot().consignerLaConsultation(julie, une.identifiant(), maintenant());
        depot().consignerLaConsultation(julie, une.identifiant(), maintenant().plusSeconds(60));

        assertThat(aVoir(julie)).isEqualTo(1);
        assertThat(aVoir(marc)).as("la lecture de Julie n'efface rien pour Marc").isEqualTo(2);
        assertThat(depot().consulteesParmi(julie, List.of(une.identifiant(), autre.identifiant())))
                .containsExactly(une.identifiant());
        assertThat(depot().consulteesParmi(julie, List.of())).isEmpty();
        assertThat(depot().compteurs(julie, PorteeDeLecture.toutLEtablissement()).ouvertes()).isEqualTo(2);
    }

    @Test
    @DisplayName("une tâche close n'est plus à voir")
    default void closeNonComptee() {
        IdentifiantEtablissement ici = etablissementNeuf();
        Tache tache = ouverte(ici);
        Tache relue = depot().tache(personne("inf.tremblay", ici), tache.identifiant()).orElseThrow();
        Instant fin = maintenant();
        relue.transiter(PAR_DEFAUT, new Tache.Passage("TERMINER", null, "inf.tremblay", fin,
                new NoteDeRealisation("Usager joint", null, fin)));
        depot().enregistrer(relue);

        assertThat(aVoir(personne("inf.julie", ici))).isZero();
    }

    @Test
    @DisplayName("les consultations d'un établissement ne se lisent pas d'un autre")
    default void rienNeFranchitLEtablissement() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        Tache tache = ouverte(ici);
        depot().consignerLaConsultation(personne("inf.julie", ici), tache.identifiant(), maintenant());

        assertThat(depot().consulteesParmi(personne("inf.julie", ailleurs), List.of(tache.identifiant()))).isEmpty();
        assertThat(aVoir(personne("inf.julie", ailleurs))).isZero();
    }
}
