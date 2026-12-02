package ca.vinaitsolution.telesoin.application.communication.echanges;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.communication.echanges.AppelDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotAppelsDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.EtatDeLAppelDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.RoleDansLeFil;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link DepotAppelsDeFil} (ADR-0182), exécuté contre chaque implémentation : un appel se range en
 * entier à chaque geste et se relit à l'identique; seuls les appels vivants des fils demandés se rendent; rien ne
 * franchit l'établissement.
 */
public abstract class ContratDuDepotDesAppelsDeFil {

    private static final Instant LE = Instant.parse("2027-03-10T14:00:00.456Z").truncatedTo(ChronoUnit.MILLIS);

    protected abstract DepotAppelsDeFil depot();

    protected abstract IdentifiantEtablissement etablissement();

    /** Un fil rangé, si l'implémentation l'exige, où « inf.gagnon » et « inf.roy » participent. */
    protected abstract Fil fil(IdentifiantEtablissement etablissement);

    protected static Fil groupe(IdentifiantEtablissement ici) {
        Fil fil = Fil.transverse(new Fil.Creation(ici, "inf.gagnon", LE.minusSeconds(60), UUID::randomUUID), "Garde");
        fil.inviter(new Fil.Invitation("inf.roy", RoleDansLeFil.MEMBRE, Optional.empty(), "inf.gagnon"),
                UUID.randomUUID(), LE.minusSeconds(30));
        return fil;
    }

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.contrat", etablissement, Set.of(), Set.of());
    }

    @Test
    @DisplayName("un appel se relit à chaque geste, invités compris; fini, il n'est plus vivant")
    void cycle() {
        IdentifiantEtablissement ici = etablissement();
        Fil fil = fil(ici);
        AppelDeFil appel = AppelDeFil.lancer(new AppelDeFil.Lancement(UUID.randomUUID(), fil.identifiant(), ici,
                "inf.gagnon", LE, true), fil);
        depot().enregistrer(appel);
        assertThat(relu(ici, appel).invites()).containsExactlyInAnyOrderElementsOf(appel.invites());
        assertThat(depot().appelsVivants(dans(ici), List.of(fil.identifiant()))).hasSize(1);

        appel.rejoindre("inf.roy", LE.plusSeconds(10));
        depot().enregistrer(appel);
        AppelDeFil enCours = relu(ici, appel);
        assertThat(enCours.etat()).isEqualTo(EtatDeLAppelDeFil.EN_COURS);
        assertThat(enCours.debuteLe()).contains(LE.plusSeconds(10));
        assertThat(enCours.lancement()).isEqualTo(appel.lancement());
        assertThat(enCours.invites()).containsExactlyInAnyOrderElementsOf(appel.invites());

        appel.quitter("inf.roy", LE.plusSeconds(20));
        appel.quitter("inf.gagnon", LE.plusSeconds(30));
        depot().enregistrer(appel);
        assertThat(relu(ici, appel).termineLe()).contains(LE.plusSeconds(30));
        assertThat(relu(ici, appel).etat()).isEqualTo(EtatDeLAppelDeFil.TERMINE);
        assertThat(depot().appelsVivants(dans(ici), List.of(fil.identifiant()))).isEmpty();
        assertThat(depot().appel(dans(etablissement()), appel.identifiant())).isEmpty();
        assertThat(depot().appelsVivants(dans(ici), List.of())).isEmpty();
    }

    private AppelDeFil relu(IdentifiantEtablissement ici, AppelDeFil appel) {
        return depot().appel(dans(ici), appel.identifiant()).orElseThrow();
    }
}
