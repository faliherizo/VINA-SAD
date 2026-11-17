package ca.vinaitsolution.telesoin.application.securite;

import static ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration.entier;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.securite.QualifierLesDetections.DemandeDeQualification;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotParametres;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ValeurDeParametre;
import ca.vinaitsolution.telesoin.domain.securite.DecisionDeQualification;
import ca.vinaitsolution.telesoin.domain.securite.EvenementDeSecuriteInvalide;
import ca.vinaitsolution.telesoin.domain.securite.Occurrence;
import ca.vinaitsolution.telesoin.domain.securite.RegleDeDetection;
import ca.vinaitsolution.telesoin.domain.securite.SujetObserve;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * FONC-S08 (Contrat 10.23.05 a) — la détection relit les traces des établissements actifs sous leurs
 * seuils, propose sans doublon; une personne de l'exploitation ouvre ou écarte, motif à l'appui.
 */
@DisplayName("Détection et qualification des événements de sécurité (FONC-S08)")
class DetectionDeSecuriteApplicationTest {

    private static final Instant MAINTENANT = Instant.parse("2027-03-16T15:00:00Z");
    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantEtablissement BSL = new IdentifiantEtablissement("SQ-BSL");
    private static final SujetObserve CURIEUX = new SujetObserve(RegleDeDetection.REFUS_REPETES, "curieux");

    private static final CatalogueDesModules CATALOGUE = CatalogueDesModules.constituer(List.of(
            DescripteurDeModule.declarer("plateforme", "1", Set.of(), Set.of("plateforme", "securite"), true)
                    .avecParametres(entier("securiteFenetreDeDetectionMinutes", 15, 1440, 60),
                            entier("securiteSeuilRefusRepetes", 2, 1000, 5),
                            entier("securiteSeuilVerrouillages", 1, 100, 1),
                            entier("securiteSeuilTramesInconnues", 1, 1000, 3))));

    /** Historique des paramètres en ajout seul, comme le port. */
    private static final class Parametres implements DepotParametres {
        private final List<IdentifiantEtablissement> etablissements = new ArrayList<>();
        private final List<ValeurDeParametre> valeurs = new ArrayList<>();

        @Override
        public List<ValeurDeParametre> historique(IdentifiantEtablissement etablissement, CleDeModule module) {
            List<ValeurDeParametre> retenues = new ArrayList<>();
            for (int i = 0; i < valeurs.size(); i++) {
                if (etablissements.get(i).equals(etablissement) && valeurs.get(i).module().equals(module)) {
                    retenues.add(valeurs.get(i));
                }
            }
            return retenues;
        }

        @Override
        public void ajouter(IdentifiantEtablissement etablissement, ValeurDeParametre valeur) {
            etablissements.add(etablissement);
            valeurs.add(valeur);
        }
    }

    private final Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private final AtomicInteger compteur = new AtomicInteger();
    private final DepotsEnMemoire.Etablissements etablissements = new DepotsEnMemoire.Etablissements();
    private final RegistreDeSecuriteEnMemoire.Detections detections = new RegistreDeSecuriteEnMemoire.Detections();
    private final RegistreDeSecuriteEnMemoire.Evenements evenements = new RegistreDeSecuriteEnMemoire.Evenements();
    private final RegistreDeSecuriteEnMemoire.Signaux signaux = new RegistreDeSecuriteEnMemoire.Signaux();
    private final Parametres parametres = new Parametres();
    private final DetecterLesEvenementsDeSecurite detecter = new DetecterLesEvenementsDeSecurite(etablissements,
            detections, signaux, new ParametresDEtablissement(CATALOGUE, parametres, horloge), horloge,
            () -> new UUID(2, compteur.incrementAndGet()));
    private final QualifierLesDetections qualifier = new QualifierLesDetections(detections, evenements, horloge,
            () -> new UUID(3, compteur.incrementAndGet()));

    {
        etablissements.enregistrer(Etablissement.inscrire(GIM, "Gaspésie", "exploitation", Instant.EPOCH));
        etablissements.enregistrer(Etablissement.inscrire(BSL, "Bas-Saint-Laurent", "exploitation", Instant.EPOCH)
                .suspendre());
    }

    private static ContexteAutorisation exploitation() {
        return new ContexteAutorisation("exploitation.a", IdentifiantEtablissement.capitaleNationale(), Set.of(),
                EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));
    }

    private static ContexteAutorisation administration() {
        return new ContexteAutorisation("admin", GIM, Set.of(), EnumSet.of(Role.ROLE_TS_ADMINISTRATION));
    }

    private void refus(IdentifiantEtablissement etablissement, int combien) {
        for (int i = 1; i <= combien; i++) {
            signaux.ajouter(etablissement, new Occurrence(CURIEUX, MAINTENANT.minus(Duration.ofMinutes(i))));
        }
    }

    private VueDetection proposerUneDetection() {
        refus(GIM, 5);
        return detecter.lancer(exploitation()).aQualifier().getFirst();
    }

    @Nested
    @DisplayName("détection")
    class Detecter {

        @Test
        @DisplayName("les établissements actifs franchissant un seuil reçoivent une proposition, une seule fois")
        void proposeSansDoublon() {
            refus(GIM, 5);
            refus(BSL, 9);

            assertThat(detecter.executer()).isEqualTo(1);
            assertThat(detecter.executer()).as("rien de neuf : rien de plus").isZero();

            VueDetection vue = VueDetection.de(detections.aQualifier().getFirst());
            assertThat(vue.etablissement()).isEqualTo("SQ-GIM");
            assertThat(vue.regle()).isEqualTo("REFUS_REPETES");
            assertThat(vue.sujet()).isEqualTo("curieux");
            assertThat(vue.occurrences()).isEqualTo(5);
            assertThat(vue.seuil()).isEqualTo(5);
            assertThat(vue.fenetreMinutes()).isEqualTo(60);
            assertThat(vue.premiere()).isEqualTo(MAINTENANT.minus(Duration.ofMinutes(5)));
            assertThat(vue.derniere()).isEqualTo(MAINTENANT.minus(Duration.ofMinutes(1)));
            assertThat(vue.releveA()).isEqualTo(MAINTENANT);
            assertThat(vue.decision()).isNull();
            assertThat(vue.evenement()).isNull();
        }

        @Test
        @DisplayName("les seuils sont des paramètres de l'établissement : relevés, ils taisent la même trace")
        void seuilsParametres() {
            parametres.ajouter(GIM, new ValeurDeParametre(new CleDeModule("plateforme"), "securiteSeuilRefusRepetes",
                    "10", LocalDate.EPOCH, "admin", Instant.EPOCH));
            refus(GIM, 5);

            assertThat(detecter.executer()).isZero();
        }

        @Test
        @DisplayName("lancée par l'exploitation, elle rend les détections à qualifier; refusée à tout autre")
        void lancement() {
            refus(GIM, 6);
            DetecterLesEvenementsDeSecurite.Passage passage = detecter.lancer(exploitation());

            assertThat(passage.proposees()).isEqualTo(1);
            assertThat(passage.aQualifier()).hasSize(1);
            assertThatThrownBy(() -> detecter.lancer(administration())).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("qualification")
    class Qualifier {

        @Test
        @DisplayName("ouverte : l'événement naît de la détection, sa prise de connaissance est l'instant du constat")
        void ouverte() {
            VueDetection proposee = proposerUneDetection();

            VueDetection qualifiee = qualifier.qualifier(exploitation(), "SQ-GIM", UUID.fromString(proposee.identifiant()),
                    new DemandeDeQualification(DecisionDeQualification.OUVERTE, "Accès répétés hors relation de soins",
                            "Refus répétés — curieux"));

            assertThat(qualifiee.decision()).isEqualTo("OUVERTE");
            assertThat(qualifiee.qualifieePar()).isEqualTo("exploitation.a");
            assertThat(qualifiee.motif()).isEqualTo("Accès répétés hors relation de soins");
            assertThat(qualifier.aQualifier(exploitation())).isEmpty();
            assertThat(evenements.de(GIM)).singleElement().satisfies(evenement -> {
                assertThat(evenement.identifiant().toString()).isEqualTo(qualifiee.evenement());
                assertThat(evenement.ouverture().priseDeConnaissance()).isEqualTo(proposee.releveA());
                assertThat(VueEvenementDeSecurite.de(evenement, MAINTENANT).origine()).isEqualTo("DETECTION");
            });
        }

        @Test
        @DisplayName("écartée avec motif; une seconde qualification est refusée")
        void ecartee() {
            UUID detection = UUID.fromString(proposerUneDetection().identifiant());
            DemandeDeQualification ecarter = new DemandeDeQualification(DecisionDeQualification.ECARTEE,
                    "Formation au poste, accès refusés attendus", null);

            assertThat(qualifier.qualifier(exploitation(), "SQ-GIM", detection, ecarter).evenement()).isNull();
            assertThat(evenements.tous()).isEmpty();
            assertThatThrownBy(() -> qualifier.qualifier(exploitation(), "SQ-GIM", detection, ecarter))
                    .isInstanceOf(EvenementDeSecuriteInvalide.class).hasMessageContaining("déjà qualifiée");
        }

        @Test
        @DisplayName("refus : ouvrir sans intitulé, détection d'un autre établissement, autre rôle")
        void refus() {
            UUID detection = UUID.fromString(proposerUneDetection().identifiant());
            DemandeDeQualification sansTitre = new DemandeDeQualification(DecisionDeQualification.OUVERTE, "m", " ");

            assertThatThrownBy(() -> qualifier.qualifier(exploitation(), "SQ-GIM", detection, sansTitre))
                    .isInstanceOf(EvenementDeSecuriteInvalide.class);
            assertThat(evenements.tous()).as("rien d'ouvert sur un refus").isEmpty();
            assertThatThrownBy(() -> qualifier.qualifier(exploitation(), "SQ-BSL", detection, sansTitre))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> qualifier.qualifier(administration(), "SQ-GIM", detection, sansTitre))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> qualifier.aQualifier(administration())).isInstanceOf(AccesRefuse.class);
            assertThat(qualifier.aQualifier(exploitation())).hasSize(1);
        }
    }
}
