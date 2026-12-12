package ca.vinaitsolution.telesoin.domain.tournee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue.Emetteur;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue.Issue;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Lot F — critères 6.4, 6.8, 6.9 et 16.11 du Devis (ADR-0050) : ce que le domaine décide de la tournée hors
 * ligne, sans lire l'horloge : version optimiste, idempotence, bornes du lot, conservation du paquet, et ce
 * qu'une saisie reçue retient.
 */
@DisplayName("Tournée hors ligne et saisies de terrain (critères 6.4, 6.8, 6.9, 16.11)")
class TourneeTest {

    static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    static final UUID OCCURRENCE = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("ICI");

    static OperationDeTerrain confirmation(int versionAttendue) {
        return new OperationDeTerrain(UUID.randomUUID(), NatureDOperation.CONFIRMATION_DE_SERVICE, OCCURRENCE,
                versionAttendue, MAINTENANT.minusSeconds(3600));
    }

    static OperationDeTerrain note() {
        return new OperationDeTerrain(UUID.randomUUID(), NatureDOperation.NOTE_D_INTERVENTION, OCCURRENCE, 0,
                MAINTENANT.minusSeconds(3600));
    }

    @Nested
    @DisplayName("Une saisie de terrain")
    class Saisie {

        @Test
        @DisplayName("porte son identifiant, sa nature, son occurrence et son instant")
        void exigeSesChamps() {
            UUID id = UUID.randomUUID();
            assertThatThrownBy(() -> new OperationDeTerrain(null, NatureDOperation.NOTE_D_INTERVENTION, OCCURRENCE,
                    0, MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OperationDeTerrain(id, null, OCCURRENCE, 0, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OperationDeTerrain(id, NatureDOperation.NOTE_D_INTERVENTION, null, 0,
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OperationDeTerrain(id, NatureDOperation.NOTE_D_INTERVENTION, OCCURRENCE, 0,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OperationDeTerrain(id, NatureDOperation.NOTE_D_INTERVENTION, OCCURRENCE, -1,
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("négative");
        }

        @Test
        @DisplayName("n'est pas datée dans l'avenir au-delà de cinq minutes de dérive")
        void pasDansLAvenir() {
            OperationDeTerrain limite = new OperationDeTerrain(UUID.randomUUID(), NatureDOperation.NOTE_D_INTERVENTION,
                    OCCURRENCE, 0, MAINTENANT.plus(OperationDeTerrain.DERIVE_TOLEREE));
            OperationDeTerrain future = new OperationDeTerrain(UUID.randomUUID(), NatureDOperation.NOTE_D_INTERVENTION,
                    OCCURRENCE, 0, MAINTENANT.plus(OperationDeTerrain.DERIVE_TOLEREE).plusSeconds(1));

            assertThatCode(() -> limite.exigerPasseeA(MAINTENANT)).doesNotThrowAnyException();
            assertThatThrownBy(() -> future.exigerPasseeA(MAINTENANT)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("heure de l'appareil");
        }

        @Test
        @DisplayName("une confirmation est en conflit si la version du service a changé depuis le téléchargement")
        void versionOptimiste() {
            assertThat(confirmation(0).estEnConflitAvec(0)).isFalse();
            assertThat(confirmation(0).estEnConflitAvec(1)).isTrue();
            assertThat(confirmation(2).estEnConflitAvec(1)).isTrue();
        }

        @Test
        @DisplayName("une note s'ajoute aux autres et n'entre jamais en conflit de version")
        void noteSansVersion() {
            assertThat(note().estEnConflitAvec(7)).isFalse();
            assertThat(NatureDOperation.NOTE_D_INTERVENTION.estVersionnee()).isFalse();
            assertThat(NatureDOperation.CONFIRMATION_DE_SERVICE.estVersionnee()).isTrue();
        }

        @Test
        @DisplayName("désigne la même saisie qu'une autre si nature et occurrence concordent")
        void memeSaisie() {
            OperationDeTerrain recue = confirmation(0);
            OperationDeTerrain autreOccurrence = new OperationDeTerrain(recue.identifiantClient(),
                    NatureDOperation.CONFIRMATION_DE_SERVICE, UUID.randomUUID(), 0, MAINTENANT);
            OperationDeTerrain autreNature = new OperationDeTerrain(recue.identifiantClient(),
                    NatureDOperation.NOTE_D_INTERVENTION, OCCURRENCE, 0, MAINTENANT);

            assertThat(confirmation(1).designeLaMemeSaisieQue(recue)).isTrue();
            assertThat(autreOccurrence.designeLaMemeSaisieQue(recue)).isFalse();
            assertThat(autreNature.designeLaMemeSaisieQue(recue)).isFalse();
        }
    }

    @Nested
    @DisplayName("Un lot de synchronisation")
    class Lot {

        @Test
        @DisplayName("contient de une à cent saisies, chacune sous un identifiant distinct")
        void bornes() {
            List<OperationDeTerrain> cent = new ArrayList<>();
            for (int rang = 0; rang < LotDeSynchronisation.TAILLE_MAXIMALE; rang++) {
                cent.add(note());
            }
            List<OperationDeTerrain> centUn = new ArrayList<>(cent);
            centUn.add(note());
            OperationDeTerrain une = note();

            assertThat(new LotDeSynchronisation(cent).operations()).hasSize(100);
            assertThatThrownBy(() -> new LotDeSynchronisation(null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new LotDeSynchronisation(List.of())).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("au moins une");
            assertThatThrownBy(() -> new LotDeSynchronisation(centUn)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("découpez");
            assertThatThrownBy(() -> new LotDeSynchronisation(List.of(une, une)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining(une.identifiantClient().toString());
        }
    }

    @Nested
    @DisplayName("Les règles de la tournée")
    class Regles {

        @Test
        @DisplayName("emportent le jour seul et se conservent vingt-quatre heures par défaut")
        void parDefaut() {
            ReglesDeLaTournee regles = ReglesDeLaTournee.parDefaut();
            LocalDate jour = LocalDate.of(2027, 3, 1);

            assertThat(regles.dernierJour(jour)).isEqualTo(jour);
            assertThat(regles.expiration(MAINTENANT)).isEqualTo(MAINTENANT.plus(Duration.ofHours(24)));
            assertThat(new ReglesDeLaTournee(1, Duration.ofHours(72)).dernierJour(jour)).isEqualTo(jour.plusDays(1));
        }

        @Test
        @DisplayName("bornent les jours emportés de 0 à 2 et la conservation de 1 à 72 heures")
        void bornes() {
            assertThatCode(() -> new ReglesDeLaTournee(2, Duration.ofHours(1))).doesNotThrowAnyException();
            assertThatThrownBy(() -> new ReglesDeLaTournee(-1, Duration.ofHours(24)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglesDeLaTournee(3, Duration.ofHours(24)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglesDeLaTournee(0, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglesDeLaTournee(0, Duration.ofMinutes(59)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglesDeLaTournee(0, Duration.ofHours(73)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("72");
        }
    }

    @Nested
    @DisplayName("Une saisie reçue")
    class Recue {

        private final Emetteur emetteur = new Emetteur(ICI, "inf.terrain");

        @Test
        @DisplayName("est imputable à un intervenant d'un établissement")
        void imputable() {
            assertThatThrownBy(() -> new Emetteur(null, "inf")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Emetteur(ICI, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Emetteur(ICI, " ")).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("appliquée, ne garde ni motif, ni tâche, ni contenu")
        void appliquee() {
            Issue issue = Issue.appliquee();

            assertThat(issue.nature()).isEqualTo(IssueDeLOperation.APPLIQUEE);
            assertThat(issue.motif()).isEmpty();
            assertThat(issue.tache()).isEmpty();
            assertThat(issue.contenu()).isEmpty();
            assertThat(new Issue(IssueDeLOperation.APPLIQUEE, null, null, null)).isEqualTo(issue);
            assertThatThrownBy(() -> new Issue(IssueDeLOperation.EN_CONFLIT, Optional.of("motif"), Optional.empty(),
                    Optional.of(" "))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("conserve");
            assertThatThrownBy(() -> new Issue(IssueDeLOperation.APPLIQUEE, Optional.of("motif"), Optional.empty(),
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("en conflit, garde son motif, sa saisie et, si elle a pu s'ouvrir, sa tâche")
        void enConflit() {
            UUID tache = UUID.randomUUID();
            Issue issue = Issue.enConflit("Version changée", Optional.of(tache), "Confirmation : …");

            assertThat(issue.tache()).contains(tache);
            assertThat(issue.contenu()).contains("Confirmation : …");
            assertThat(Issue.enConflit("Version changée", null, "Note").tache()).isEmpty();
            assertThatThrownBy(() -> Issue.enConflit("Version changée", Optional.empty(), null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("conserve");
            assertThatThrownBy(() -> Issue.enConflit(" ", Optional.empty(), "Note"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("motif");
            assertThat(Issue.enConflit("Version changée", null, "Note", "type=t").rejouable()).contains("type=t");
            assertThat(Issue.enConflit("Version changée", null, "Note", " ").rejouable()).isEmpty();
            assertThat(new Issue(IssueDeLOperation.EN_CONFLIT, Optional.of("motif"), null, Optional.of("Note"), null)
                    .rejouable()).isEmpty();
            assertThatThrownBy(() -> new Issue(IssueDeLOperation.REFUSEE, Optional.of("motif"), Optional.empty(),
                    Optional.empty(), Optional.of("type=t"))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("rejouer");
        }

        @Test
        @DisplayName("refusée, garde son motif et rien d'autre")
        void refusee() {
            Issue issue = Issue.refusee("Hors de votre tournée");

            assertThat(issue.motif()).contains("Hors de votre tournée");
            assertThatThrownBy(() -> Issue.refusee(null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Issue(IssueDeLOperation.REFUSEE, Optional.of("motif"),
                    Optional.empty(), Optional.of("contenu"))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Issue(IssueDeLOperation.REFUSEE, Optional.of("motif"),
                    Optional.of(UUID.randomUUID()), Optional.empty())).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("tâche");
            assertThatThrownBy(() -> new Issue(null, null, null, null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("porte son identifiant, son émetteur, sa saisie, son issue et son instant")
        void complete() {
            OperationDeTerrain operation = note();
            Issue issue = Issue.appliquee();
            UUID id = UUID.randomUUID();
            OperationRecue recue = new OperationRecue(id, emetteur, operation, null, issue, MAINTENANT);

            assertThat(recue.usager()).isEmpty();
            assertThatThrownBy(() -> new OperationRecue(null, emetteur, operation, Optional.empty(), issue,
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OperationRecue(id, null, operation, Optional.empty(), issue, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OperationRecue(id, emetteur, null, Optional.empty(), issue, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OperationRecue(id, emetteur, operation, Optional.empty(), null,
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new OperationRecue(id, emetteur, operation, Optional.empty(), issue, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Ce que la tournée emporte")
    class Emporte {

        private final IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());

        @Test
        @DisplayName("une visite a son occurrence, son jour, son horaire et sa prestation")
        void visite() {
            VisiteDeTournee.Horaire horaire = new VisiteDeTournee.Horaire("09:00", "10:00");
            VisiteDeTournee.Prestation prestation = new VisiteDeTournee.Prestation("Domicile", "Soins", "Domicile");
            LocalDate jour = LocalDate.of(2027, 3, 1);

            assertThat(new VisiteDeTournee(OCCURRENCE, jour, horaire, prestation, null, false).usager()).isEmpty();
            assertThatThrownBy(() -> new VisiteDeTournee(null, jour, horaire, prestation, Optional.empty(), false))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VisiteDeTournee(OCCURRENCE, null, horaire, prestation, Optional.empty(),
                    false)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VisiteDeTournee(OCCURRENCE, jour, null, prestation, Optional.empty(), false))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VisiteDeTournee(OCCURRENCE, jour, horaire, null, Optional.empty(), false))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un dossier nomme son usager, et rien d'autre n'y est exigé")
        void dossier() {
            DossierDeTournee minimal = new DossierDeTournee(usager, "Jeanne T.", null, null, null);

            assertThat(minimal.adresse()).isEmpty();
            assertThat(minimal.consignes()).isEmpty();
            assertThat(minimal.plans()).isEmpty();
            assertThat(minimal.plansALire()).isEmpty();
            assertThat(new DossierDeTournee(usager, "Jeanne T.", null, null, null, null).plansALire()).isEmpty();
            assertThatThrownBy(() -> new DossierDeTournee(null, "Jeanne T.", Optional.empty(), List.of(), List.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierDeTournee(usager, null, Optional.empty(), List.of(), List.of()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierDeTournee(usager, " ", Optional.empty(), List.of(), List.of()))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("les listes de la saisie sont vides plutôt qu'absentes")
        void listes() {
            ListesDeSaisie vides = new ListesDeSaisie(null, null, null);
            ListesDeSaisie.Choix realise = new ListesDeSaisie.Choix("1", "Réalisé", "REALISE", false);

            assertThat(vides.statuts()).isEmpty();
            assertThat(vides.motifs()).isEmpty();
            assertThat(vides.typesDeNote()).isEmpty();
            assertThat(vides.services()).isEmpty();
            assertThat(vides.taches()).isEmpty();
            assertThat(new ListesDeSaisie(List.of(realise), List.of(), List.of()).statuts()).containsExactly(realise);
        }

        @Test
        @DisplayName("US-620 (7.1) : les services et les tâches voyagent avec les listes, vides plutôt qu'absents")
        void servicesEtTaches() {
            ListesDeSaisie.Choix soins = new ListesDeSaisie.Choix("s1", "Soins infirmiers", null, false);
            ListesDeSaisie.Choix bain = new ListesDeSaisie.Choix("t1", "Bain", null, false);
            ListesDeSaisie avec = new ListesDeSaisie(List.of(), List.of(), List.of(), List.of(soins), List.of(bain));
            ListesDeSaisie sans = new ListesDeSaisie(List.of(), List.of(), List.of(), null, null);

            assertThat(avec.services()).containsExactly(soins);
            assertThat(avec.taches()).containsExactly(bain);
            assertThat(sans.services()).isEmpty();
            assertThat(sans.taches()).isEmpty();
            assertThat(avec.modes()).isEmpty();
        }

        @Test
        @DisplayName("US-623 (Q19) : les modes de réalisation voyagent avec les listes, vides plutôt qu'absents")
        void modesDeRealisation() {
            ListesDeSaisie.Choix visio = new ListesDeSaisie.Choix("m1", "Visioconférence", null, false);
            ListesDeSaisie avec = new ListesDeSaisie(List.of(), List.of(), List.of(), List.of(), List.of(),
                    List.of(visio));
            ListesDeSaisie sans = new ListesDeSaisie(List.of(), List.of(), List.of(), List.of(), List.of(), null);

            assertThat(avec.modes()).containsExactly(visio);
            assertThat(sans.modes()).isEmpty();
        }
    }
}
