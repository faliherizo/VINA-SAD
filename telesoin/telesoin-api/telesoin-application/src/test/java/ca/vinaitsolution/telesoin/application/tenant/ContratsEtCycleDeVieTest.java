package ca.vinaitsolution.telesoin.application.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ContratsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FinsDeContratEnMemoire;
import ca.vinaitsolution.telesoin.application.identite.PlafondDesLicences;
import ca.vinaitsolution.telesoin.domain.donnees.ContenuDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.EngagementDeFinDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.FichierDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.PaquetDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.RemiseDeFinDeContratManquante;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.tenant.EtatDuTenant;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Contrat, plafond de licences et cycle de vie (DYN-01)")
class ContratsEtCycleDeVieTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final ContexteAutorisation EXPLOITANT = new ContexteAutorisation("exploitation",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));
    private static final LocalDate DEBUT = LocalDate.parse("2027-04-01");

    private final DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
    private final ContratsEnMemoire contrats = new ContratsEnMemoire();
    private final GererLesContrats gerer = new GererLesContrats(etablissements, contrats, contrats,
            List.of("Canada — Québec", "Canada — Ontario"));
    private final FinsDeContratEnMemoire finsDeContrat = new FinsDeContratEnMemoire();
    private final GererLesEtablissements registre = new GererLesEtablissements(etablissements, finsDeContrat,
            contrats, vise -> Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));

    {
        etablissements.enregistrer(Etablissement.inscrire(GIM, "Gaspésie", "exploitation", Instant.EPOCH));
    }

    private static GererLesContrats.Saisie saisie(Integer plafond, String region) {
        return new GererLesContrats.Saisie("Lot 1", DEBUT, DEBUT.plusYears(4), 1, plafond, 90, region);
    }

    @Test
    @DisplayName("sans contrat, la consommation se lit quand même; un contrat saisi garde ses options exercées")
    void contrat() {
        contrats.consommant(GIM, 3);
        GererLesContrats.VueContrat vide = gerer.consulter(EXPLOITANT, "SQ-GIM");
        assertThat(vide.contrat()).isNull();
        assertThat(vide.licences().consommees()).isEqualTo(3);
        assertThat(vide.regionsAutorisees()).containsExactly("Canada — Québec", "Canada — Ontario");

        gerer.definir(EXPLOITANT, "SQ-GIM", saisie(4, "Canada — Québec"));
        GererLesContrats.VueContrat prolonge = gerer.exercerUneOption(EXPLOITANT, "SQ-GIM");
        assertThat(prolonge.finEffective()).isEqualTo(DEBUT.plusYears(5));

        GererLesContrats.VueContrat redefini = gerer.definir(EXPLOITANT, "SQ-GIM", saisie(10, "Canada — Ontario"));
        assertThat(redefini.optionsExercees()).as("redéfinir ne remet pas les options à zéro").isEqualTo(1);
        assertThat(redefini.licences()).extracting("plafond", "alerte").containsExactly(10, false);
    }

    @Test
    @DisplayName("refuse une région hors du Canada déclarée, un établissement inconnu, une option sans contrat, un autre rôle")
    void refus() {
        assertThatThrownBy(() -> gerer.definir(EXPLOITANT, "SQ-GIM", saisie(4, "États-Unis — Virginie")))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("10.23.04");
        assertThatThrownBy(() -> gerer.consulter(EXPLOITANT, "SQ-XX")).isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> gerer.exercerUneOption(EXPLOITANT, "SQ-GIM")).isInstanceOf(RessourceIntrouvable.class);
        ContexteAutorisation administration = new ContexteAutorisation("admin", GIM, Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
        assertThatThrownBy(() -> gerer.consulter(administration, "SQ-GIM")).isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("le plafond atteint refuse un compte qui consomme une licence, pas un compte d'usager")
    void plafond() {
        PlafondDesLicences plafond = new PlafondDesLicences(contrats, contrats);
        plafond.exigerUnePlaceLibre(GIM, Set.of(Role.ROLE_TS_INTERVENANT));

        gerer.definir(EXPLOITANT, "SQ-GIM", saisie(3, "Canada — Québec"));
        contrats.consommant(GIM, 3);
        assertThatThrownBy(() -> plafond.exigerUnePlaceLibre(GIM, Set.of(Role.ROLE_TS_INTERVENANT)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("plafond de 3 licences");
        plafond.exigerUnePlaceLibre(GIM, Set.of(Role.ROLE_TS_USAGER));

        gerer.definir(EXPLOITANT, "SQ-GIM", saisie(4, "Canada — Québec"));
        plafond.exigerUnePlaceLibre(GIM, Set.of(Role.ROLE_TS_INTERVENANT));
    }

    @Test
    @DisplayName("le registre inscrit en préparation, met en service, engage la clôture puis clôture")
    void cycleDeVie() {
        GererLesEtablissements.VueEtablissement prepare = registre.inscrire(EXPLOITANT,
                new GererLesEtablissements.Inscription("SQ-BSL", "Bas-Saint-Laurent", true));
        assertThat(prepare.etat()).isEqualTo("EN_PREPARATION");
        assertThat(prepare.actif()).isFalse();

        registre.mettreEnService(EXPLOITANT, "SQ-BSL");
        registre.engagerLaCloture(EXPLOITANT, "SQ-BSL");
        remettreLePaquetDeFinDeContrat(new IdentifiantEtablissement("SQ-BSL"));
        registre.cloturer(EXPLOITANT, "SQ-BSL");
        assertThat(registre.lister(EXPLOITANT)).filteredOn(vue -> vue.code().equals("SQ-BSL"))
                .singleElement().extracting(GererLesEtablissements.VueEtablissement::etat).isEqualTo("CLOTURE");
        assertThat(registre.inscrire(EXPLOITANT, new GererLesEtablissements.Inscription("SQ-CHA", "Chaudière"))
                .etat()).isEqualTo("ACTIF");
    }

    @Test
    @DisplayName("FONC-S05 — l'engagement fixe l'échéance à 30 jours suivant l'expiration du contrat consigné")
    void echeanceFixeeALEngagement() {
        gerer.definir(EXPLOITANT, "SQ-GIM", new GererLesContrats.Saisie("Lot 1", LocalDate.parse("1965-01-01"),
                LocalDate.parse("1969-12-15"), 0, null, 90, "Canada — Québec"));

        registre.engagerLaCloture(EXPLOITANT, "SQ-GIM");

        EngagementDeFinDeContrat engagement = finsDeContrat.de(GIM).orElseThrow().engagement();
        assertThat(engagement.engageePar()).isEqualTo("exploitation");
        assertThat(engagement.engageeA()).isEqualTo(Instant.EPOCH);
        assertThat(engagement.expiration()).isEqualTo(LocalDate.parse("1969-12-15"));
        assertThat(engagement.echeance()).isEqualTo(LocalDate.parse("1970-01-14"));
    }

    @Test
    @DisplayName("DYN-05 — la fin du contrat et son échéance sont des jours civils de l'établissement")
    void echeanceAuCalendrierDeLEtablissement() {
        // 2026-11-18 06:00 UTC : déjà le 18 à Toronto (1 h), encore le 17 à Vancouver (22 h).
        Instant nuit = Instant.parse("2026-11-18T06:00:00Z");
        GererLesEtablissements aDeuxFuseaux = new GererLesEtablissements(etablissements, finsDeContrat, contrats,
                vise -> Clock.fixed(nuit, ZoneId.of(vise.equals(GIM) ? "America/Vancouver" : "America/Toronto")));
        IdentifiantEtablissement estrie = new IdentifiantEtablissement("SQ-EST");
        etablissements.enregistrer(Etablissement.inscrire(estrie, "Estrie", "exploitation", Instant.EPOCH));

        aDeuxFuseaux.engagerLaCloture(EXPLOITANT, "SQ-GIM");
        aDeuxFuseaux.engagerLaCloture(EXPLOITANT, "SQ-EST");

        EngagementDeFinDeContrat aVancouver = finsDeContrat.de(GIM).orElseThrow().engagement();
        assertThat(aVancouver.expiration()).isEqualTo(LocalDate.parse("2026-11-17"));
        assertThat(aVancouver.echeance()).isEqualTo(LocalDate.parse("2026-12-17"));
        assertThat(finsDeContrat.de(estrie).orElseThrow().engagement().echeance())
                .isEqualTo(LocalDate.parse("2026-12-18"));
    }

    @Test
    @DisplayName("FONC-S05 — la clôture définitive est refusée tant que le paquet n'est pas remis")
    void clotureSansRemiseRefusee() {
        registre.engagerLaCloture(EXPLOITANT, "SQ-GIM");

        assertThatThrownBy(() -> registre.cloturer(EXPLOITANT, "SQ-GIM"))
                .isInstanceOf(RemiseDeFinDeContratManquante.class);
        assertThat(etablissements.parIdentifiant(GIM).orElseThrow().etat()).isEqualTo(EtatDuTenant.EN_CLOTURE);

        remettreLePaquetDeFinDeContrat(GIM);
        registre.cloturer(EXPLOITANT, "SQ-GIM");
        assertThat(etablissements.parIdentifiant(GIM).orElseThrow().etat()).isEqualTo(EtatDuTenant.CLOTURE);
    }

    @Test
    @DisplayName("FONC-S05 — un établissement en clôture sans échéance consignée ne se clôture pas non plus")
    void clotureSansSuiviRefusee() {
        etablissements.enregistrer(etablissements.parIdentifiant(GIM).orElseThrow().engagerLaCloture());

        assertThatThrownBy(() -> registre.cloturer(EXPLOITANT, "SQ-GIM"))
                .isInstanceOf(RemiseDeFinDeContratManquante.class);
    }

    @Test
    @DisplayName("un établissement actif se refuse à la clôture pour son état, avant toute question de remise")
    void clotureDUnEtablissementActif() {
        assertThatThrownBy(() -> registre.cloturer(EXPLOITANT, "SQ-GIM"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Seul un établissement en clôture");
    }

    private void remettreLePaquetDeFinDeContrat(IdentifiantEtablissement etablissement) {
        Empreinte empreinte = new Empreinte("c".repeat(64));
        PaquetDeDonnees paquet = new PaquetDeDonnees(
                new EnTeteDuPaquet(UUID.randomUUID(), etablissement, Instant.EPOCH, "exploitation"),
                new ContenuDuPaquet("049-fin-de-contrat", List.of(new FichierDuPaquet("manifeste.json", 0, 1, empreinte)),
                        empreinte, 10),
                Optional.empty());
        finsDeContrat.enregistrer(finsDeContrat.de(etablissement).orElseThrow()
                .remettre(paquet, "Dépôt sécurisé", "exploitation", Instant.EPOCH));
    }
}
