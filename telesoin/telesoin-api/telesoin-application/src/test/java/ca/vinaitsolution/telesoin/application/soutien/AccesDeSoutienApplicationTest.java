package ca.vinaitsolution.telesoin.application.soutien;

import static ca.vinaitsolution.telesoin.application.soutien.MondeDuSoutien.AILLEURS;
import static ca.vinaitsolution.telesoin.application.soutien.MondeDuSoutien.ICI;
import static ca.vinaitsolution.telesoin.application.soutien.MondeDuSoutien.administration;
import static ca.vinaitsolution.telesoin.application.soutien.MondeDuSoutien.intervenante;
import static ca.vinaitsolution.telesoin.application.soutien.MondeDuSoutien.soutien;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.soutien.DemandeDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.PorteeDuSoutien;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Devis 16.7 — accès de soutien : demande, décision, usage (ADR-0037)")
class AccesDeSoutienApplicationTest {

    private final MondeDuSoutien monde = new MondeDuSoutien();

    private UUID demander(Set<PorteeDuSoutien> portees, int heures) {
        return monde.demander.demander(soutien("soutien.a"), ICI.code(),
                new DemandeDeSoutien("Diagnostic", "BIL-9", portees, heures)).identifiant();
    }

    private UUID enCours(PorteeDuSoutien... portees) {
        UUID acces = demander(Set.of(portees), 4);
        monde.decider.approuver(administration("admin.b", ICI), acces, null);
        return acces;
    }

    @Test
    @DisplayName("la vue dit la demande, la situation et l'échéance au fuseau de l'établissement")
    void vueComplete() {
        UUID acces = demander(Set.of(PorteeDuSoutien.JOURNAL, PorteeDuSoutien.CONFIGURATION), 3);
        VueAccesDeSoutien vue = monde.decider.approuver(administration("admin.b", ICI), acces, 2);

        assertThat(vue.demandeur()).isEqualTo("soutien.a");
        assertThat(vue.motif()).isEqualTo("Diagnostic");
        assertThat(vue.referenceDuBillet()).isEqualTo("BIL-9");
        assertThat(vue.heuresDemandees()).isEqualTo(3);
        assertThat(vue.portees()).extracting(VueAccesDeSoutien.VuePortee::code)
                .containsExactly("CONFIGURATION", "JOURNAL");
        assertThat(vue.demandeLe()).isEqualTo(MondeDuSoutien.DEBUT);
        assertThat(vue.debut()).isEqualTo(MondeDuSoutien.DEBUT);
        assertThat(vue.fin()).isEqualTo(MondeDuSoutien.DEBUT.plus(Duration.ofHours(2)));
        assertThat(vue.echeanceLocale()).isEqualTo(LocalDateTime.parse("2026-11-19T12:00"));
        assertThat(vue.decisions()).singleElement().satisfies(decision -> {
            assertThat(decision.nature()).isEqualTo("APPROBATION");
            assertThat(decision.par()).isEqualTo("admin.b");
            assertThat(decision.le()).isEqualTo(MondeDuSoutien.DEBUT);
        });
    }

    @Test
    @DisplayName("l'établissement refuse avec un motif; la demande ne se décide plus")
    void refus() {
        UUID acces = demander(Set.of(PorteeDuSoutien.CONFIGURATION), 1);
        VueAccesDeSoutien refusee = monde.decider.refuser(administration("admin.b", ICI), acces, "Aucun billet ici");
        assertThat(refusee.situation()).isEqualTo("REFUSE");
        assertThat(refusee.decisions().getFirst().motif()).isEqualTo("Aucun billet ici");
        assertThatThrownBy(() -> monde.decider.approuver(administration("admin.c", ICI), acces, null))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("une décision concurrente est refusée par le dépôt")
    void decisionConcurrente() {
        UUID acces = demander(Set.of(PorteeDuSoutien.CONFIGURATION), 1);
        var perimee = monde.acces.get(acces);
        monde.decider.refuser(administration("admin.b", ICI), acces, "Non");
        assertThatThrownBy(() -> monde.portes.acces().decider(perimee.approuver("admin.c", null, Instant.now())))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("la révocation exige la permission de décider, et prend effet aussitôt")
    void revocation() {
        UUID acces = enCours(PorteeDuSoutien.CONFIGURATION);
        assertThatThrownBy(() -> monde.decider.revoquer(intervenante(), acces, "x")).isInstanceOf(AccesRefuse.class);
        assertThat(monde.decider.revoquer(administration("admin.b", ICI), acces, "Close").situation())
                .isEqualTo("REVOQUE");
        assertThat(monde.decider.enCours(administration("admin.b", ICI))).isEmpty();
    }

    @Test
    @DisplayName("l'établissement liste ses accès, et seulement les siens")
    void listeDeLEtablissement() {
        demander(Set.of(PorteeDuSoutien.CONFIGURATION), 1);
        assertThat(monde.decider.lister(administration("admin.b", ICI))).hasSize(1);
        assertThat(monde.decider.lister(administration("admin.x", AILLEURS))).isEmpty();
        assertThatThrownBy(() -> monde.decider.lister(intervenante())).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> monde.decider.enCours(intervenante())).isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("les actes d'un accès d'ailleurs, ou inconnu, sont introuvables")
    void actesIntrouvables() {
        UUID acces = demander(Set.of(PorteeDuSoutien.CONFIGURATION), 1);
        assertThatThrownBy(() -> monde.decider.actes(administration("admin.x", AILLEURS), acces))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> monde.decider.actes(administration("admin.b", ICI), UUID.randomUUID()))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> monde.decider.actes(intervenante(), acces)).isInstanceOf(AccesRefuse.class);
        assertThat(monde.decider.actes(administration("admin.b", ICI), acces)).isEmpty();
    }

    @Test
    @DisplayName("le journal se lit dans la période demandée, sous la seule portée journal")
    void journal() {
        UUID acces = enCours(PorteeDuSoutien.JOURNAL);
        monde.journaliser(ICI, Duration.ofDays(2));
        monde.journaliser(ICI, Duration.ofHours(1));
        monde.journaliser(AILLEURS, Duration.ofHours(1));
        Instant maintenant = monde.maintenant();

        var lues = monde.agir.journal(soutien("soutien.a"), ICI.code(), acces, maintenant.minus(Duration.ofHours(3)),
                maintenant, Pagination.premiere());

        assertThat(lues.elements()).singleElement().satisfies(entree -> {
            assertThat(entree.auteur()).isEqualTo("intervenante");
            assertThat(entree.roles()).containsExactly("ROLE_TS_INTERVENANT");
            assertThat(entree.reussi()).isTrue();
            assertThat(entree.libelleActe()).isNotBlank();
            assertThat(entree.dureeMillisecondes()).isEqualTo(5);
            assertThat(entree.survenuA()).isEqualTo(maintenant.minus(Duration.ofHours(1)));
        });
        assertThatThrownBy(() -> monde.agir.configuration(soutien("soutien.a"), ICI.code(), acces))
                .isInstanceOf(AccesRefuse.class);
        assertThat(monde.actes).hasSize(1);
    }

    @Test
    @DisplayName("une lecture du journal en échec ne laisse aucun acte")
    void lectureEnEchecSansActe() {
        UUID acces = enCours(PorteeDuSoutien.JOURNAL);
        Instant maintenant = monde.maintenant();
        assertThatThrownBy(() -> monde.agir.journal(soutien("soutien.a"), ICI.code(), acces, maintenant,
                maintenant.minusSeconds(1), Pagination.premiere())).isInstanceOf(RegleMetierViolee.class);
        assertThat(monde.actes).isEmpty();
    }

    @Test
    @DisplayName("seule l'exploitation agit sous un accès et liste les accès")
    void exploitationSeulement() {
        UUID acces = enCours(PorteeDuSoutien.CONFIGURATION);
        assertThatThrownBy(() -> monde.agir.configuration(administration("admin.b", ICI), ICI.code(), acces))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> monde.demander.lister(administration("admin.b", ICI)))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> monde.agir.configuration(soutien("soutien.a"), "INCONNU", acces))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("le plafond par défaut de la plateforme vaut tant que l'établissement n'en fixe pas")
    void plafondParDefaut() {
        assertThatThrownBy(() -> demander(Set.of(PorteeDuSoutien.CONFIGURATION), 9))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("(8 h)");
    }
}
