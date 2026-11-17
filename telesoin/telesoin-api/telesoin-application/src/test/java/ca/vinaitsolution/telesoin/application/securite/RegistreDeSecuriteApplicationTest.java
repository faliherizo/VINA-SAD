package ca.vinaitsolution.telesoin.application.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDOuverture;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDObservation;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDeComplement;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDeCompteRendu;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDeMesure;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDePreuve;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDeRapport;
import ca.vinaitsolution.telesoin.application.securite.DemandesAuRegistre.DemandeDeSignalement;
import ca.vinaitsolution.telesoin.application.securite.VueEvenementDeSecurite.VueInscription;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.securite.EtatDeLaMesure;
import ca.vinaitsolution.telesoin.domain.securite.EvenementDeSecuriteInvalide;
import ca.vinaitsolution.telesoin.domain.securite.RubriqueDuSignalement;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * FONC-S08 (Contrat 10.23.05) — l'exploitation tient le registre et signale; l'organisme consulte les
 * événements de son établissement, et seulement les siens, et y ajoute ses observations.
 */
@DisplayName("Registre des événements de sécurité (FONC-S08)")
class RegistreDeSecuriteApplicationTest {

    private static final Instant MAINTENANT = Instant.parse("2027-03-16T15:00:00Z");
    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantEtablissement BSL = new IdentifiantEtablissement("SQ-BSL");
    private static final LocalDate JOUR = LocalDate.parse("2027-03-16");
    private static final String CONSULTER = "plateforme.evenements-securite.consulter";
    private static final String OBSERVER = "plateforme.evenements-securite.observer";

    private final DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
    private final RegistreDeSecuriteEnMemoire.Evenements depot = new RegistreDeSecuriteEnMemoire.Evenements();
    private final AtomicInteger compteur = new AtomicInteger();
    private final Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private final TenirLeRegistreDeSecurite registre = new TenirLeRegistreDeSecurite(etablissements, depot, horloge,
            () -> new UUID(0, compteur.incrementAndGet()));
    private final ConsulterLeRegistreDeSecurite consulter = new ConsulterLeRegistreDeSecurite(depot, horloge,
            () -> new UUID(1, compteur.incrementAndGet()));

    {
        etablissements.enregistrer(Etablissement.inscrire(GIM, "Gaspésie", "exploitation", Instant.EPOCH));
        etablissements.enregistrer(Etablissement.inscrire(BSL, "Bas-Saint-Laurent", "exploitation", Instant.EPOCH));
    }

    private static ContexteAutorisation exploitation() {
        return new ContexteAutorisation("exploitation.a", IdentifiantEtablissement.capitaleNationale(), Set.of(),
                EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));
    }

    private static ContexteAutorisation administration(IdentifiantEtablissement etablissement, String... permissions) {
        return new ContexteAutorisation("admin." + etablissement.code(), etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_ADMINISTRATION)).avecPermissions(Set.of(permissions));
    }

    private static DemandeDeSignalement signalement(Integer personnes, List<DemandeDeMesure> mesures) {
        return new DemandeDeSignalement(null, "Journal en cours d'analyse", "Consultations répétées refusées",
                null, JOUR.minusDays(1), JOUR, true, personnes, 0, true, mesures);
    }

    private VueEvenementDeSecurite ouvrir(IdentifiantEtablissement etablissement) {
        return registre.ouvrir(exploitation(), etablissement.code(),
                new DemandeDOuverture("Refus répétés d'un compte", MAINTENANT.minusSeconds(3600)));
    }

    private static UUID id(VueEvenementDeSecurite vue) {
        return UUID.fromString(vue.identifiant());
    }

    @Nested
    @DisplayName("l'exploitation tient le registre")
    class Tenue {

        @Test
        @DisplayName("ouverture : à signaler, l'écart court depuis la prise de connaissance")
        void ouverture() {
            VueEvenementDeSecurite vue = ouvrir(GIM);

            assertThat(vue.etablissement()).isEqualTo("SQ-GIM");
            assertThat(vue.origine()).isEqualTo("SAISIE");
            assertThat(vue.etape()).isEqualTo("A_SIGNALER");
            assertThat(vue.signale()).isFalse();
            assertThat(vue.ecartDeSignalementSecondes()).isEqualTo(3600);
            assertThat(vue.ouvertPar()).isEqualTo("exploitation.a");
            assertThat(vue.signalement()).isNull();
            assertThat(vue.rapport()).isNull();

            VueEvenementDeSecurite maintenant = registre.ouvrir(exploitation(), "SQ-GIM",
                    new DemandeDOuverture("Courriel d'un usager", null));
            assertThat(maintenant.priseDeConnaissance()).isEqualTo(MAINTENANT);
        }

        @Test
        @DisplayName("signalement : rubriques et mesures initiales, délai figé; un second est refusé")
        void signalementEtMesures() {
            UUID evenement = id(ouvrir(GIM));
            VueEvenementDeSecurite signale = registre.signaler(exploitation(), "SQ-GIM", evenement, signalement(12,
                    List.of(new DemandeDeMesure("Compte suspendu", EtatDeLaMesure.PRISE, JOUR))));

            assertThat(signale.etape()).isEqualTo("SIGNALE");
            assertThat(signale.signale()).isTrue();
            assertThat(signale.ecartDeSignalementSecondes()).isEqualTo(3600);
            assertThat(signale.signalement().raisonSiInconnus()).isEqualTo("Journal en cours d'analyse");
            assertThat(signale.signalement().renseignementsVises()).isNull();
            assertThat(signale.signalement().personnes()).isEqualTo(12);
            assertThat(signale.signalement().survenuAu()).isEqualTo(JOUR);
            assertThat(signale.signalement().signalePar()).isEqualTo("exploitation.a");
            assertThat(signale.inscriptions()).singleElement().satisfies(mesure -> {
                assertThat(mesure.nature()).isEqualTo("MESURE");
                assertThat(mesure.precision()).isEqualTo("PRISE");
                assertThat(mesure.date()).isEqualTo(JOUR);
            });
            assertThat(depot.de(GIM, evenement)).get().satisfies(enregistre ->
                    assertThat(enregistre.suites().inscriptions()).hasSize(1));
            assertThatThrownBy(() -> registre.signaler(exploitation(), "SQ-GIM", evenement, signalement(12, null)))
                    .isInstanceOf(EvenementDeSecuriteInvalide.class).hasMessageContaining("déjà signalé");
        }

        @Test
        @DisplayName("rubrique v) absente : refusée, au besoin approximative mais jamais muette")
        void personnesExigees() {
            UUID evenement = id(ouvrir(GIM));
            assertThatThrownBy(() -> registre.signaler(exploitation(), "SQ-GIM", evenement, signalement(null, null)))
                    .isInstanceOf(EvenementDeSecuriteInvalide.class).hasMessageContaining("Rubrique v)");
            DemandeDeSignalement sansQuebec = new DemandeDeSignalement("Noms", null, "c", null, JOUR, null, false,
                    3, null, false, null);
            assertThatThrownBy(() -> registre.signaler(exploitation(), "SQ-GIM", evenement, sansQuebec))
                    .isInstanceOf(EvenementDeSecuriteInvalide.class).hasMessageContaining("Rubrique v)");
        }

        @Test
        @DisplayName("mesures, comptes rendus, preuves, compléments et rapport s'ajoutent, signés")
        void suites() {
            UUID evenement = id(ouvrir(GIM));
            registre.signaler(exploitation(), "SQ-GIM", evenement, signalement(3, List.of()));
            VueEvenementDeSecurite avecMesure = registre.consignerUneMesure(exploitation(), "SQ-GIM", evenement,
                    new DemandeDeMesure("Second facteur exigé", EtatDeLaMesure.ENVISAGEE, JOUR.plusDays(7)));
            String mesure = avecMesure.inscriptions().getFirst().identifiant();
            registre.rendreCompte(exploitation(), "SQ-GIM", evenement,
                    new DemandeDeCompteRendu(UUID.fromString(mesure), "Appliqué; aucun refus depuis"));
            registre.consignerUnePreuve(exploitation(), "SQ-GIM", evenement,
                    new DemandeDePreuve("Export du journal", "Coffre ESSAI, empreinte 9f2c"));
            registre.completer(exploitation(), "SQ-GIM", evenement,
                    new DemandeDeComplement(RubriqueDuSignalement.CIRCONSTANCES_ET_CAUSE, "Mot de passe partagé"));
            VueEvenementDeSecurite rapporte = registre.rapporter(exploitation(), "SQ-GIM", evenement,
                    new DemandeDeRapport("Mot de passe partagé", "Compte suspendu", "Second facteur exigé"));

            assertThat(rapporte.etape()).isEqualTo("RAPPORT_PRODUIT");
            assertThat(rapporte.rapport().mesuresDePrevention()).isEqualTo("Second facteur exigé");
            assertThat(rapporte.rapport().produitPar()).isEqualTo("exploitation.a");
            assertThat(rapporte.inscriptions()).extracting(VueInscription::nature)
                    .containsExactly("MESURE", "COMPTE_RENDU", "PREUVE", "COMPLEMENT");
            assertThat(rapporte.inscriptions().get(1).mesure()).isEqualTo(mesure);
            assertThat(rapporte.inscriptions().get(2).precision()).isEqualTo("Coffre ESSAI, empreinte 9f2c");
            assertThat(rapporte.inscriptions().get(3).precision()).isEqualTo("CIRCONSTANCES_ET_CAUSE");
            assertThat(rapporte.inscriptions()).allSatisfy(inscription -> {
                assertThat(inscription.auteur()).isEqualTo("exploitation.a");
                assertThat(inscription.a()).isEqualTo(MAINTENANT);
            });
        }

        @Test
        @DisplayName("refus : sans le rôle d'exploitation, établissement inconnu, événement d'un autre établissement")
        void refus() {
            UUID evenement = id(ouvrir(GIM));
            DemandeDOuverture demande = new DemandeDOuverture("Titre", null);
            assertThatThrownBy(() -> registre.ouvrir(administration(GIM, CONSULTER, OBSERVER), "SQ-GIM", demande))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> registre.ouvrir(exploitation(), "T-INCONNU", demande))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> registre.consignerUnePreuve(exploitation(), "SQ-BSL", evenement,
                    new DemandeDePreuve("p", "c"))).isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("l'organisme consulte et observe")
    class Organisme {

        @Test
        @DisplayName("l'exploitation lit tout le registre; l'établissement, ses événements seulement")
        void cloisonnement() {
            ouvrir(GIM);
            ouvrir(BSL);

            assertThat(consulter.pourLExploitation(exploitation())).extracting(VueEvenementDeSecurite::etablissement)
                    .containsExactlyInAnyOrder("SQ-GIM", "SQ-BSL");
            assertThat(consulter.pourLEtablissement(administration(GIM, CONSULTER)))
                    .extracting(VueEvenementDeSecurite::etablissement).containsExactly("SQ-GIM");
            assertThatThrownBy(() -> consulter.pourLEtablissement(administration(GIM)))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> consulter.pourLExploitation(administration(GIM, CONSULTER)))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("une observation s'ajoute à l'événement de son établissement, jamais à celui d'un autre")
        void observation() {
            UUID chezGim = id(ouvrir(GIM));
            UUID chezBsl = id(ouvrir(BSL));

            VueEvenementDeSecurite observe = consulter.observer(administration(GIM, OBSERVER), chezGim,
                    new DemandeDObservation("Qui a été avisé à l'interne ?"));
            assertThat(observe.inscriptions()).singleElement().satisfies(observation -> {
                assertThat(observation.nature()).isEqualTo("OBSERVATION");
                assertThat(observation.auteur()).isEqualTo("admin.SQ-GIM");
            });
            assertThatThrownBy(() -> consulter.observer(administration(GIM, OBSERVER), chezBsl,
                    new DemandeDObservation("x"))).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> consulter.observer(administration(GIM, CONSULTER), chezGim,
                    new DemandeDObservation("x"))).isInstanceOf(AccesRefuse.class);
            assertThat(depot.de(BSL, chezBsl)).get().satisfies(intact ->
                    assertThat(intact.suites().inscriptions()).isEmpty());
        }
    }
}
