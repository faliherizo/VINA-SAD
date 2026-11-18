package ca.vinaitsolution.telesoin.application.alerte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.EtatAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.SignalementAlerte;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * FONC-T01 — portée d'équipe : un rôle limité à l'équipe ne traite que les alertes des équipes dont
 * la personne est membre; un rôle à la portée de l'établissement n'en est pas affecté.
 */
@DisplayName("Traitement d'une alerte — portée d'équipe (FONC-T01)")
class PorteeDuTraitementTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-17T15:00:00Z");
    private static final IdentifiantEtablissement CAPITALE = new IdentifiantEtablissement("SQ-CN");
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final String TRAITER = "telesurveillance.alertes.traiter";
    private static final IdentifiantEquipe EST = new IdentifiantEquipe(UUID.randomUUID());
    private static final IdentifiantEquipe OUEST = new IdentifiantEquipe(UUID.randomUUID());

    private DepotsEnMemoire.Alertes alertes;
    private DepotsEnMemoire.Organisation organisation;
    private TraiterAlerte traiter;

    @BeforeEach
    void preparer() {
        alertes = new DepotsEnMemoire.Alertes();
        organisation = new DepotsEnMemoire.Organisation();
        organisation.enregistrerEquipe(Equipe.constituer(EST, CAPITALE, "PS-EST", "Équipe Est", Set.of("inf.roy")));
        Equipe ouest = Equipe.constituer(OUEST, CAPITALE, "PS-OUEST", "Équipe Ouest", Set.of("inf.roy", "inf.ly"));
        ouest.desactiver();
        organisation.enregistrerEquipe(ouest);
        traiter = new TraiterAlerte(alertes, organisation, new ReferentielsDEssai().consultation(),
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private Alerte alerteDe(IdentifiantEquipe equipe) {
        Alerte alerte = Alerte.generer(new SignalementAlerte(USAGER, CAPITALE, "SPO2-BAS", "Saturation basse",
                NiveauAlerte.URGENTE, Parametre.SATURATION_OXYGENE, new BigDecimal("87"), Seuil.auMoins(92), 1,
                UUID.randomUUID(), equipe), MAINTENANT);
        alertes.enregistrer(alerte);
        return alerte;
    }

    /** Une personne sans rôle codé clinique, qui tient la permission d'un rôle personnalisé. */
    private static ContexteAutorisation personnalise(String compte, boolean limiteALEquipe) {
        ContexteAutorisation resolu = new ContexteAutorisation(compte, CAPITALE, Set.of(), Set.of(Role.ROLE_TS_PARC))
                .avecPermissions(Set.of(TRAITER));
        return limiteALEquipe ? resolu.avecPortee(Set.of(TRAITER)) : resolu;
    }

    @Test
    @DisplayName("membre de l'équipe responsable : la permission s'exerce")
    void membre() {
        Alerte alerte = alerteDe(EST);
        traiter.consulter(personnalise("inf.roy", true), alerte.identifiant());
        assertThat(alertes.parIdentifiant(personnalise("inf.roy", true), alerte.identifiant()).orElseThrow().etat())
                .isEqualTo(EtatAlerte.CONSULTEE);
    }

    @Test
    @DisplayName("hors de ses équipes, d'une équipe désactivée ou d'une alerte sans équipe : refusé")
    void horsDeSesEquipes() {
        UUID dAutrui = alerteDe(EST).identifiant();
        UUID inactive = alerteDe(OUEST).identifiant();
        UUID sansEquipe = alerteDe(null).identifiant();

        assertThatThrownBy(() -> traiter.consulter(personnalise("inf.ly", true), dAutrui))
                .isInstanceOf(AccesRefuse.class).hasMessageContaining("vos équipes");
        assertThatThrownBy(() -> traiter.prendreEnCharge(personnalise("inf.ly", true), inactive))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> traiter.fermer(personnalise("inf.roy", true), sansEquipe, null, "x"))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("à la portée de l'établissement, ou par le rôle de départ : aucune restriction d'équipe")
    void etablissement() {
        UUID dAutrui = alerteDe(EST).identifiant();
        traiter.consulter(personnalise("inf.ly", false), dAutrui);
        traiter.consulter(new ContexteAutorisation("inf.ly", CAPITALE, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT)),
                alerteDe(null).identifiant());
        assertThat(alertes.parIdentifiant(personnalise("inf.ly", false), dAutrui).orElseThrow().etat())
                .isEqualTo(EtatAlerte.CONSULTEE);
    }
}
