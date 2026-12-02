package ca.vinaitsolution.telesoin.application.travaux;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.travaux.AnnonceDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.EnvironnementDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.FenetreDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.PlageDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.PorteeDesTravaux;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-586 (Devis 14.8; ADR-0187) — le bandeau des travaux annoncés, pour toute personne connectée. */
@DisplayName("Bandeau des travaux annoncés (US-586)")
class ConsulterLesTravauxAnnoncesTest {

    private static final Instant MAINTENANT = Instant.parse("2027-02-10T15:00:00Z");
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement GASPESIE = new IdentifiantEtablissement("SQ-GIM");
    private static final FenetreDeTravaux.Signature ANNONCE =
            new FenetreDeTravaux.Signature("exploitant", Instant.parse("2027-01-01T15:00:00Z"));

    private final TravauxEnMemoire.Fenetres fenetres = new TravauxEnMemoire.Fenetres();
    private final ConsulterLesTravauxAnnonces bandeau = new ConsulterLesTravauxAnnonces(fenetres,
            EnvironnementDesTravaux.PRODUCTION, Clock.fixed(MAINTENANT, ZoneOffset.UTC));

    private FenetreDeTravaux fenetre(EnvironnementDesTravaux environnement, Duration dans, PorteeDesTravaux portee) {
        Instant debut = MAINTENANT.plus(dans);
        FenetreDeTravaux fenetre = FenetreDeTravaux.annoncer(UUID.randomUUID(), new AnnonceDeTravaux(environnement,
                new PlageDeTravaux(debut, debut.plus(Duration.ofHours(2))), portee,
                new AnnonceDeTravaux.Motif("Mise à niveau", "Upgrade"), new AnnonceDeTravaux.Regime(false, true)),
                ANNONCE);
        fenetres.enregistrer(fenetre);
        return fenetre;
    }

    @Test
    @DisplayName("les travaux de l'environnement servi, qui touchent l'établissement, dans les 30 jours ou en cours")
    void bandeau() {
        PorteeDesTravaux toute = PorteeDesTravaux.deTouteLaPlateforme();
        FenetreDeTravaux enCours = fenetre(EnvironnementDesTravaux.PRODUCTION, Duration.ofHours(-1), toute);
        FenetreDeTravaux bientot = fenetre(EnvironnementDesTravaux.PRODUCTION, Duration.ofDays(3),
                PorteeDesTravaux.des(Set.of(CAPITALE)));
        fenetre(EnvironnementDesTravaux.PRODUCTION, Duration.ofDays(3), PorteeDesTravaux.des(Set.of(GASPESIE)));
        fenetre(EnvironnementDesTravaux.PRODUCTION, Duration.ofDays(31), toute);
        fenetre(EnvironnementDesTravaux.PRODUCTION, Duration.ofHours(-3), toute);
        fenetre(EnvironnementDesTravaux.ESSAI_ET_FORMATION, Duration.ofDays(2), toute);
        FenetreDeTravaux annulee = fenetre(EnvironnementDesTravaux.PRODUCTION, Duration.ofDays(4), toute);
        fenetres.enregistrer(annulee.annuler(new FenetreDeTravaux.Signature("exploitant", MAINTENANT)));

        ContexteAutorisation intervenant = new ContexteAutorisation("inf.tremblay", CAPITALE, Set.of(),
                Set.of(Role.ROLE_TS_INTERVENANT));
        assertThat(bandeau.consulter(intervenant)).containsExactly(
                new ConsulterLesTravauxAnnonces.TravauxAnnonces(enCours.identifiant(),
                        EnvironnementDesTravaux.PRODUCTION, enCours.annonce().plage().debut(),
                        enCours.annonce().plage().fin(), "Mise à niveau", "Upgrade", true),
                new ConsulterLesTravauxAnnonces.TravauxAnnonces(bientot.identifiant(),
                        EnvironnementDesTravaux.PRODUCTION, bientot.annonce().plage().debut(),
                        bientot.annonce().plage().fin(), "Mise à niveau", "Upgrade", false));

        ContexteAutorisation exploitation = new ContexteAutorisation("exploitant", GASPESIE, Set.of(),
                Set.of(Role.ROLE_TS_SUPER_ADMIN));
        assertThat(bandeau.consulter(exploitation)).as("même règle que pour toute personne connectée")
                .extracting(ConsulterLesTravauxAnnonces.TravauxAnnonces::identifiant)
                .doesNotContain(bientot.identifiant()).contains(enCours.identifiant()).hasSize(2);
    }
}
