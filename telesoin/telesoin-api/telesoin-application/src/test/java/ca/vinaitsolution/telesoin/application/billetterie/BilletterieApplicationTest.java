package ca.vinaitsolution.telesoin.application.billetterie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.incident.AlerteRecue;
import ca.vinaitsolution.telesoin.application.incident.RecevoirLesAlertes;
import ca.vinaitsolution.telesoin.application.incident.RegistreDesIncidentsEnMemoire;
import ca.vinaitsolution.telesoin.domain.billetterie.CalendrierDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.CategorieDeDemande;
import ca.vinaitsolution.telesoin.domain.billetterie.DelaiCible;
import ca.vinaitsolution.telesoin.domain.billetterie.EtatDuBillet;
import ca.vinaitsolution.telesoin.domain.billetterie.NatureDeLEvenement;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.ReglesDuSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.SaisieDeLaDemande;
import ca.vinaitsolution.telesoin.domain.incident.EtatDuSignal;
import ca.vinaitsolution.telesoin.domain.incident.GraviteDIncident;
import ca.vinaitsolution.telesoin.domain.incident.RespectDeLaCible;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Billetterie du soutien — cas d'utilisation (Devis 14.1, 14.2, 13.8; ADR-0105)")
class BilletterieApplicationTest {

    static final ZoneId QUEBEC = ZoneId.of("America/Toronto");
    static final IdentifiantEtablissement CN = IdentifiantEtablissement.capitaleNationale();
    static final IdentifiantEtablissement AT = IdentifiantEtablissement.abitibiTemiscamingue();
    static final SaisieDeLaDemande SAISIE = new SaisieDeLaDemande(CategorieDeDemande.ANOMALIE, "Agenda vide",
            "L'agenda de l'équipe ne s'affiche plus.", PrioriteDeSoutien.P2);

    private final AtomicReference<Instant> maintenant = new AtomicReference<>(local("2026-11-24T09:00"));
    private BilletterieEnMemoire billetterie;
    private DemanderDuSoutien demander;
    private TraiterLesDemandesDeSoutien traiter;
    private ConsulterLeRapportDuSoutien rapport;
    private RegistreDesIncidentsEnMemoire registre;
    private RecevoirLesAlertes recevoir;

    static Instant local(String quand) {
        return LocalDateTime.parse(quand).atZone(QUEBEC).toInstant();
    }

    static DelaiCible delai(String notation) {
        return DelaiCible.depuisLaNotation(notation).orElseThrow();
    }

    static ReglesDuSoutien regles(Optional<Duration> reouverture) {
        return new ReglesDuSoutien(new CalendrierDeSoutien(QUEBEC, LocalTime.of(8, 0), LocalTime.of(17, 0),
                Set.of(LocalDate.of(2026, 12, 25))), Optional.of(delai("ouvrables:PT2H")),
                new EnumMap<>(Map.of(PrioriteDeSoutien.P1, delai("reception:PT30M/PT3H"),
                        PrioriteDeSoutien.P2, delai("reception:PT30M/PT3H"))),
                new EnumMap<>(Map.of(PrioriteDeSoutien.P1, delai("horloge:PT3H"),
                        PrioriteDeSoutien.P2, delai("horloge:PT3H"))), reouverture);
    }

    static ContexteAutorisation personne(String qui, IdentifiantEtablissement etablissement, Role role) {
        return new ContexteAutorisation(qui, etablissement, Set.of(), EnumSet.of(role));
    }

    static ContexteAutorisation soutien() {
        return personne("soutien.a", CN, Role.ROLE_TS_SUPER_ADMIN);
    }

    private void preparer(Optional<Duration> reouverture) {
        billetterie = new BilletterieEnMemoire();
        Clock horloge = new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return maintenant.get();
            }
        };
        PortesDeLaBilletterie portes = new PortesDeLaBilletterie(billetterie, billetterie, regles(reouverture),
                horloge, UUID::randomUUID);
        demander = new DemanderDuSoutien(portes);
        traiter = new TraiterLesDemandesDeSoutien(portes);
        rapport = new ConsulterLeRapportDuSoutien(portes);
        registre = new RegistreDesIncidentsEnMemoire();
        recevoir = new RecevoirLesAlertes(registre, horloge, new OuvrirLesDemandesDesIncidents(portes));
    }

    @BeforeEach
    void avant() {
        preparer(Optional.empty());
    }

    private void aLHeure(String quand) {
        maintenant.set(local(quand));
    }

    private VueDuBillet ouvrirPourLouise() {
        return demander.ouvrir(personne("louise", CN, Role.ROLE_TS_INTERVENANT), SAISIE);
    }

    @Nested
    @DisplayName("Côté établissement")
    class Etablissement {

        @Test
        @DisplayName("ouvrir rend un numéro de référence de l'année, l'état « ouvert » et l'échéance de prise en charge")
        void ouvrir() {
            VueDuBillet vue = ouvrirPourLouise();
            assertThat(vue.numero()).isEqualTo("SOU-2026-000001");
            assertThat(ouvrirPourLouise().numero()).isEqualTo("SOU-2026-000002");
            assertThat(vue.etat()).isEqualTo(EtatDuBillet.OUVERT);
            assertThat(vue.etablissement()).isEqualTo(CN.code());
            assertThat(vue.demandeur()).isEqualTo("louise");
            assertThat(vue.priorite()).isNull();
            assertThat(vue.graviteDeclaree()).isEqualTo(PrioriteDeSoutien.P2);
            assertThat(vue.priseEnCharge().limite()).isEqualTo(local("2026-11-24T11:00"));
            assertThat(vue.priseEnCharge().respect()).isEqualTo(RespectDeLaCible.EN_COURS);
            assertThat(vue.resolution().respect()).isEqualTo(RespectDeLaCible.SANS_CIBLE);
            assertThat(vue.incident()).isNull();
            assertThat(vue.faits()).singleElement().satisfies(fait ->
                    assertThat(fait.nature()).isEqualTo(NatureDeLEvenement.OUVERTURE));
        }

        @Test
        @DisplayName("sans la permission de demander : refus; usager et partenaire n'ouvrent rien")
        void refus() {
            assertThatThrownBy(() -> demander.ouvrir(personne("u", CN, Role.ROLE_TS_USAGER), SAISIE))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> demander.lister(personne("p", CN, Role.ROLE_TS_PARTENAIRE)))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("chacun voit les siennes; l'administration voit celles de l'établissement; un autre "
                + "établissement, aucune")
        void visibilite() {
            VueDuBillet sienne = ouvrirPourLouise();
            demander.ouvrir(personne("marc", CN, Role.ROLE_TS_PILOTAGE), SAISIE);
            demander.ouvrir(personne("jeanne", AT, Role.ROLE_TS_ADMINISTRATION), SAISIE);

            assertThat(demander.lister(personne("louise", CN, Role.ROLE_TS_INTERVENANT)))
                    .extracting(VueDuBillet::demandeur).containsExactly("louise");
            assertThat(demander.lister(personne("admin", CN, Role.ROLE_TS_ADMINISTRATION)))
                    .extracting(VueDuBillet::demandeur).containsExactlyInAnyOrder("louise", "marc");
            assertThat(demander.consulter(personne("admin", CN, Role.ROLE_TS_ADMINISTRATION), sienne.identifiant())
                    .numero()).isEqualTo(sienne.numero());
            assertThatThrownBy(() -> demander.consulter(personne("marc", CN, Role.ROLE_TS_PILOTAGE),
                    sienne.identifiant())).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> demander.consulter(personne("louise", AT, Role.ROLE_TS_INTERVENANT),
                    sienne.identifiant())).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> demander.consulter(personne("louise", CN, Role.ROLE_TS_INTERVENANT),
                    UUID.randomUUID())).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("le demandeur commente, ferme une demande résolue; il ne lit jamais les notes internes")
        void suivre() {
            ContexteAutorisation louise = personne("louise", CN, Role.ROLE_TS_INTERVENANT);
            UUID id = ouvrirPourLouise().identifiant();
            traiter.prendreEnCharge(soutien(), id);
            traiter.commenter(soutien(), id, new TraiterLesDemandesDeSoutien.Commentaire("Piste interne.", true));
            traiter.commenter(soutien(), id, new TraiterLesDemandesDeSoutien.Commentaire("Nous regardons.", false));
            assertThat(demander.commenter(louise, id, "Toujours vide.").faits())
                    .noneMatch(VueDuBillet.Fait::interne).extracting(VueDuBillet.Fait::texte)
                    .contains("Nous regardons.", "Toujours vide.").doesNotContain("Piste interne.");
            traiter.resoudre(soutien(), id, "Index reconstruit.");
            VueDuBillet fermee = demander.fermer(louise, id);
            assertThat(fermee.etat()).isEqualTo(EtatDuBillet.FERME);
            assertThatThrownBy(() -> demander.rouvrir(louise, id, "Encore.")).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une demande résolue se rouvre; avec un délai, même fermée, tant qu'il n'est pas écoulé")
        void rouvrir() {
            ContexteAutorisation louise = personne("louise", CN, Role.ROLE_TS_INTERVENANT);
            UUID id = ouvrirPourLouise().identifiant();
            traiter.prendreEnCharge(soutien(), id);
            traiter.resoudre(soutien(), id, "Fait.");
            assertThat(demander.rouvrir(louise, id, "Le problème revient.").etat())
                    .isEqualTo(EtatDuBillet.PRIS_EN_CHARGE);

            preparer(Optional.of(Duration.ofDays(7)));
            UUID autre = ouvrirPourLouise().identifiant();
            traiter.prendreEnCharge(soutien(), autre);
            traiter.resoudre(soutien(), autre, "Fait.");
            demander.fermer(louise, autre);
            aLHeure("2026-11-30T09:00");
            assertThat(demander.rouvrir(louise, autre, "Revenu.").etat()).isEqualTo(EtatDuBillet.PRIS_EN_CHARGE);
        }
    }

    @Nested
    @DisplayName("Côté soutien")
    class Soutien {

        @Test
        @DisplayName("la file des demandes non fermées; qualifier, prendre en charge, résoudre; notes internes vues")
        void traiter() {
            UUID id = ouvrirPourLouise().identifiant();
            UUID fermee = ouvrirPourLouise().identifiant();
            traiter.prendreEnCharge(soutien(), fermee);
            traiter.resoudre(soutien(), fermee, "Fait.");
            traiter.fermer(soutien(), fermee);

            assertThat(traiter.file(soutien())).extracting(VueDuBillet::identifiant).containsExactly(id);
            aLHeure("2026-11-24T09:10");
            assertThat(traiter.qualifier(soutien(), id, PrioriteDeSoutien.P1).priorite())
                    .isEqualTo(PrioriteDeSoutien.P1);
            aLHeure("2026-11-24T09:20");
            VueDuBillet prise = traiter.prendreEnCharge(soutien(), id);
            assertThat(prise.priseEnCharge().respect()).isEqualTo(RespectDeLaCible.RESPECTEE);
            assertThat(prise.priseEnCharge().delaiReelMinutes()).isEqualTo(20L);
            assertThat(prise.resolution().limite()).isEqualTo(local("2026-11-24T12:20"));
            traiter.commenter(soutien(), id, new TraiterLesDemandesDeSoutien.Commentaire("Note.", true));
            assertThat(traiter.consulter(soutien(), id).faits()).anyMatch(VueDuBillet.Fait::interne);
            aLHeure("2026-11-24T13:00");
            assertThat(traiter.resoudre(soutien(), id, "Redémarré.").resolution().respect())
                    .isEqualTo(RespectDeLaCible.DEPASSEE);
        }

        @Test
        @DisplayName("réservé au soutien de la plateforme; une demande inconnue est introuvable")
        void refus() {
            ContexteAutorisation admin = personne("admin", CN, Role.ROLE_TS_ADMINISTRATION);
            UUID id = ouvrirPourLouise().identifiant();
            assertThatThrownBy(() -> traiter.file(admin)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> traiter.consulter(admin, id)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> traiter.prendreEnCharge(admin, id)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> rapport.duMois(admin, null)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> traiter.consulter(soutien(), UUID.randomUUID()))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("le rapport du mois : demandes, priorités, respect des cibles, délais réels, cibles en clair")
        void rapportDuMois() {
            UUID id = ouvrirPourLouise().identifiant();
            traiter.qualifier(soutien(), id, PrioriteDeSoutien.P1);
            aLHeure("2026-11-24T09:20");
            traiter.prendreEnCharge(soutien(), id);
            aLHeure("2026-11-24T11:00");
            traiter.resoudre(soutien(), id, "Fait.");
            ouvrirPourLouise();

            VueDuRapportDuSoutien vue = rapport.duMois(soutien(), YearMonth.of(2026, 11));
            assertThat(vue.mois()).isEqualTo("2026-11");
            assertThat(vue.fuseau()).isEqualTo("America/Toronto");
            assertThat(vue.demandes()).isEqualTo(2);
            assertThat(vue.parPriorite()).contains(new VueDuRapportDuSoutien.Compte(PrioriteDeSoutien.P1, 1));
            assertThat(vue.nonQualifiees()).isOne();
            assertThat(vue.ouvertesParLaSupervision()).isZero();
            assertThat(vue.priseEnCharge()).isEqualTo(new VueDuRapportDuSoutien.Indicateurs(1, 0, 1, 0, 20L, 20L));
            assertThat(vue.resolution()).isEqualTo(new VueDuRapportDuSoutien.Indicateurs(1, 0, 0, 1, 100L, 100L));
            assertThat(vue.priseEnChargeGenerale()).isEqualTo("2 h ouvrables");
            assertThat(vue.cibles()).contains(new VueDuRapportDuSoutien.Cible(PrioriteDeSoutien.P3,
                    PrioriteDeSoutien.P3.definition(), "non fixé", "non fixé"));
            assertThat(vue.calendrier()).contains("08:00 à 17:00").contains("1 jour(s) férié(s)");
            assertThat(vue.source()).contains("ADR-0105");
            assertThat(rapport.duMois(soutien(), null).mois()).isEqualTo("2026-11");
            assertThat(rapport.duMois(soutien(), YearMonth.of(2026, 10)).demandes()).isZero();
            assertThat(rapport.duMois(soutien(), YearMonth.of(2026, 10)).priseEnCharge().moyenMinutes()).isNull();
        }
    }

    @Nested
    @DisplayName("Demandes ouvertes par la supervision")
    class Supervision {

        private AlerteRecue alerte(GraviteDIncident gravite, EtatDuSignal etat, String debut, String fin) {
            return new AlerteRecue("a1b2c3d4e5f60718", "TelesoinInstanceInjoignable", gravite, etat,
                    "Une instance ne répond plus.", local(debut), Optional.ofNullable(fin).map(
                    BilletterieApplicationTest::local));
        }

        @Test
        @DisplayName("une alerte P1 ouvre une demande, une seule même si la notification se répète; son "
                + "rétablissement s'y note une fois")
        void ouverture() {
            recevoir.recevoir(List.of(alerte(GraviteDIncident.P1, EtatDuSignal.DECLENCHE, "2026-11-24T03:00", null)));
            recevoir.recevoir(List.of(alerte(GraviteDIncident.P1, EtatDuSignal.DECLENCHE, "2026-11-24T03:00", null)));
            List<VueDuBillet> file = traiter.file(soutien());
            assertThat(file).singleElement().satisfies(vue -> {
                assertThat(vue.etablissement()).isNull();
                assertThat(vue.demandeur()).isEqualTo("supervision");
                assertThat(vue.priorite()).isEqualTo(PrioriteDeSoutien.P1);
                assertThat(vue.categorie()).isEqualTo(CategorieDeDemande.INCIDENT);
                assertThat(vue.incident().alerte()).isEqualTo("TelesoinInstanceInjoignable");
                assertThat(vue.incident().retabliA()).isNull();
                // Reçue à 9 h, pendant les heures de soutien : 30 minutes (Contrat 10.19.03, niveau 1).
                assertThat(vue.priseEnCharge().limite()).isEqualTo(local("2026-11-24T09:30"));
            });
            assertThat(registre.signaux()).hasSize(1);

            AlerteRecue resolue = alerte(GraviteDIncident.P1, EtatDuSignal.RESOLU, "2026-11-24T03:00",
                    "2026-11-24T04:30");
            recevoir.recevoir(List.of(resolue));
            recevoir.recevoir(List.of(resolue));
            VueDuBillet apres = traiter.file(soutien()).getFirst();
            assertThat(apres.incident().retabliA()).isEqualTo(local("2026-11-24T04:30"));
            assertThat(apres.faits()).filteredOn(fait -> fait.nature() == NatureDeLEvenement.RETABLISSEMENT_D_INCIDENT)
                    .hasSize(1);
            assertThat(apres.etat()).isEqualTo(EtatDuBillet.OUVERT);
        }

        @Test
        @DisplayName("une nouvelle occurrence se rattache à la demande non fermée; après fermeture, une autre s'ouvre")
        void rattachement() {
            recevoir.recevoir(List.of(alerte(GraviteDIncident.P2, EtatDuSignal.DECLENCHE, "2026-11-24T03:00", null)));
            recevoir.recevoir(List.of(alerte(GraviteDIncident.P2, EtatDuSignal.DECLENCHE, "2026-11-24T05:00", null)));
            recevoir.recevoir(List.of(alerte(GraviteDIncident.P2, EtatDuSignal.DECLENCHE, "2026-11-24T05:00", null)));
            recevoir.recevoir(List.of(alerte(GraviteDIncident.P2, EtatDuSignal.RESOLU, "2026-11-24T05:00",
                    "2026-11-24T06:00")));
            VueDuBillet billet = traiter.file(soutien()).getFirst();
            assertThat(traiter.file(soutien())).hasSize(1);
            assertThat(billet.faits()).extracting(VueDuBillet.Fait::nature).containsSubsequence(
                    NatureDeLEvenement.RATTACHEMENT_D_INCIDENT, NatureDeLEvenement.RETABLISSEMENT_D_INCIDENT);
            assertThat(billet.faits()).filteredOn(fait -> fait.nature() == NatureDeLEvenement.RATTACHEMENT_D_INCIDENT)
                    .hasSize(1);

            traiter.prendreEnCharge(soutien(), billet.identifiant());
            traiter.resoudre(soutien(), billet.identifiant(), "Instance remplacée.");
            traiter.fermer(soutien(), billet.identifiant());
            recevoir.recevoir(List.of(alerte(GraviteDIncident.P2, EtatDuSignal.DECLENCHE, "2026-11-25T03:00", null)));
            assertThat(traiter.file(soutien())).singleElement()
                    .satisfies(vue -> assertThat(vue.numero()).isEqualTo("SOU-2026-000002"));
        }

        @Test
        @DisplayName("P3, P4 et alertes non qualifiées restent au registre; une résolution sans demande ne fait rien")
        void autresGravites() {
            recevoir.recevoir(List.of(alerte(GraviteDIncident.P3, EtatDuSignal.DECLENCHE, "2026-11-24T03:00", null),
                    alerte(GraviteDIncident.P4, EtatDuSignal.DECLENCHE, "2026-11-24T03:10", null),
                    alerte(GraviteDIncident.NON_QUALIFIEE, EtatDuSignal.DECLENCHE, "2026-11-24T03:20", null),
                    alerte(GraviteDIncident.P1, EtatDuSignal.RESOLU, "2026-11-24T03:30", "2026-11-24T03:40")));
            assertThat(traiter.file(soutien())).isEmpty();
            assertThat(registre.signaux()).hasSize(4);
        }
    }
}
