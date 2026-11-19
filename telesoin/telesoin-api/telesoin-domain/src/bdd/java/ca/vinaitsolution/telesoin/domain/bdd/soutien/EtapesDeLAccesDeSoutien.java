package ca.vinaitsolution.telesoin.domain.bdd.soutien;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.soutien.AccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.ActeDuSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.DemandeDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.PorteeDuSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.SituationDeLAcces;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Accès de soutien encadré » (lot TI 12, CE-01 à CE-18).
 *
 * <p>Instants fixes : le domaine reçoit le temps, il ne le lit pas.
 */
public class EtapesDeLAccesDeSoutien {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final String MOTIF = "Diagnostic d'un envoi de notifications";
    private static final String BILLET = "BIL-2026-101";

    private int plafond;
    private AccesDeSoutien acces;
    private ActeDuSoutien acte;
    private RuntimeException refus;

    @Etantdonné("un établissement dont le plafond d'accès de soutien est de {int} heures")
    public void plafond(int heures) {
        plafond = heures;
    }

    @Etantdonné("{string} a demandé {int} heures pour la portée {string} à {string}")
    public void aDemande(String qui, int heures, String portee, String instant) {
        demande(qui, heures, portee, instant);
        assertThat(refus).isNull();
    }

    @Quand("{string} demande {int} heures pour la portée {string} à {string}")
    public void demande(String qui, int heures, String portee, String instant) {
        tenter(() -> acces = AccesDeSoutien.demander(UUID.randomUUID(), ICI, qui,
                new DemandeDeSoutien(MOTIF, BILLET, Set.of(PorteeDuSoutien.valueOf(portee)), heures), plafond,
                Instant.parse(instant)));
    }

    @Quand("{string} demande un accès au motif {string}, billet {string}, portée {string}")
    public void demandeIncomplete(String qui, String motif, String billet, String portee) {
        Set<PorteeDuSoutien> portees = portee.isBlank() ? Set.of() : Set.of(PorteeDuSoutien.valueOf(portee));
        tenter(() -> acces = AccesDeSoutien.demander(UUID.randomUUID(), ICI, qui,
                new DemandeDeSoutien(motif, billet, portees, 1), plafond, Instant.parse("2026-11-19T15:00:00Z")));
    }

    @Etantdonné("{string} a approuvé l'accès à {string}")
    public void aApprouve(String qui, String instant) {
        approuve(qui, instant);
        assertThat(refus).isNull();
    }

    @Quand("{string} approuve l'accès à {string}")
    public void approuve(String qui, String instant) {
        tenter(() -> acces = acces.approuver(qui, null, Instant.parse(instant)));
    }

    @Quand("{string} approuve l'accès pour {int} heures à {string}")
    public void approuvePour(String qui, int heures, String instant) {
        tenter(() -> acces = acces.approuver(qui, heures, Instant.parse(instant)));
    }

    @Etantdonné("{string} a refusé l'accès à {string}")
    public void aRefuse(String qui, String instant) {
        refuse(qui, "Pas de billet ouvert chez nous", instant);
        assertThat(refus).isNull();
    }

    @Quand("{string} refuse l'accès au motif {string} à {string}")
    public void refuse(String qui, String motif, String instant) {
        tenter(() -> acces = acces.refuser(qui, motif, Instant.parse(instant)));
    }

    @Quand("{string} révoque l'accès au motif {string} à {string}")
    public void revoque(String qui, String motif, String instant) {
        tenter(() -> acces = acces.revoquer(qui, motif, Instant.parse(instant)));
    }

    @Quand("{string} lit {string} à {string}")
    public void lit(String qui, String portee, String instant) {
        tenter(() -> acte = acces.utiliser(UUID.randomUUID(), qui, PorteeDuSoutien.valueOf(portee),
                Instant.parse(instant)));
    }

    @Alors("l'accès est {string} à {string}")
    public void situation(String attendue, String instant) {
        assertThat(acces.situationLe(Instant.parse(instant))).isEqualTo(SituationDeLAcces.valueOf(attendue));
    }

    @Alors("l'accès prend fin à {string}")
    public void fin(String instant) {
        assertThat(acces.fin()).contains(Instant.parse(instant));
    }

    @Alors("l'échéance au fuseau {string} est {string}")
    public void echeance(String fuseau, String locale) {
        assertThat(acces.echeanceAuCalendrier(ZoneId.of(fuseau))).contains(LocalDateTime.parse(locale));
    }

    @Alors("la demande est refusée par une règle contenant {string}")
    public void demandeRefuseeParRegle(String fragment) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(fragment);
    }

    @Alors("la décision est refusée par une règle contenant {string}")
    public void decisionRefuseeParRegle(String fragment) {
        demandeRefuseeParRegle(fragment);
    }

    @Alors("la décision est refusée pour accès")
    public void refusPourAcces() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("{string} ne peut pas lire {string} à {string}")
    public void nePeutPasLire(String qui, String portee, String instant) {
        assertThatThrownBy(() -> acces.utiliser(UUID.randomUUID(), qui, PorteeDuSoutien.valueOf(portee),
                Instant.parse(instant))).isInstanceOf(AccesRefuse.class);
    }

    @Alors("un acte du soutien est rattaché à l'accès, portée {string}")
    public void acteRattache(String portee) {
        assertThat(refus).isNull();
        assertThat(acte.acces()).isEqualTo(acces.identifiant());
        assertThat(acte.portee()).isEqualTo(PorteeDuSoutien.valueOf(portee));
        assertThat(acte.etablissement()).isEqualTo(ICI);
    }

    private void tenter(Runnable geste) {
        refus = null;
        try {
            geste.run();
        } catch (RegleMetierViolee | AccesRefuse echec) {
            refus = echec;
        }
    }
}
