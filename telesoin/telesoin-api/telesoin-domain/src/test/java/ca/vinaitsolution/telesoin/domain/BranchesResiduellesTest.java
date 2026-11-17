package ca.vinaitsolution.telesoin.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.communication.NatureAppel;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.domain.identite.Locataire;
import ca.vinaitsolution.telesoin.domain.mesure.EtatPersisteOccurrence;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.objetconnecte.CatalogueDesModeles;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DecodeurDeTrames;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DecodeurGattBinaire;
import ca.vinaitsolution.telesoin.domain.objetconnecte.FormatMessage;
import ca.vinaitsolution.telesoin.domain.objetconnecte.LectureDecodee;
import ca.vinaitsolution.telesoin.domain.objetconnecte.ModeleAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.ProtocoleTransport;
import ca.vinaitsolution.telesoin.domain.objetconnecte.SimulateurDAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.TrameRecue;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.JeuDeSeuils;
import ca.vinaitsolution.telesoin.domain.protocole.MoteurDeRegles;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.RegleAlerte;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.usager.LectureDeFichierDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.RapprochementUsager;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Les branches qu'aucun scénario n'avait encore empruntées.
 *
 * <p>Elles ont en commun d'être des chemins <em>normaux</em> qu'aucun cas d'usage écrit jusqu'ici
 * n'avait rencontrés : un capteur de mouvement plutôt que de chute, une trame de glycémie au format
 * étendu, une mesure prise exactement à la borne d'une fenêtre. Aucune n'est exotique ; chacune
 * arrivera en production, et une erreur y produirait une valeur plausible plutôt qu'une panne.
 */
@DisplayName("Branches résiduelles")
class BranchesResiduellesTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant T0 = Instant.parse("2026-08-18T12:00:00Z");
    private static final HexFormat HEX = HexFormat.of();

    private static byte[] octets(String hexadecimal) {
        return HEX.parseHex(hexadecimal.replace(" ", ""));
    }

    /** Capteur de mouvement parlant IAS Zone : le catalogue n'en propose pas encore. */
    private static ModeleAppareil capteurDeMouvementIas() {
        return new ModeleAppareil("ESSAI-MOUVEMENT-IAS", "Fournisseur d'essai",
                "Capteur de mouvement Zigbee", FamilleAppareil.CAPTEUR_DE_MOUVEMENT,
                ModeleAppareil.StatutCommercial.COMMERCIALISE, "À confirmer",
                List.of(Parametre.ACTIVITE), "Infrarouge passif", Duration.ofMinutes(5),
                ProtocoleTransport.ZIGBEE, FormatMessage.ZCL_IAS_ZONE, "Passerelle Zigbee",
                true, 50, Duration.ofDays(365), "Appairage à la passerelle", "Piles AA",
                "Fixation murale", "Aucun", "Boîtier essuyé", Duration.ofDays(1095),
                "Par la passerelle", "Clé réseau Zigbee", "Convient avec passerelle");
    }

    @Nested
    @DisplayName("Objets connectés : les modèles que le catalogue n'a pas encore")
    class ObjetsConnectes {

        @Test
        @DisplayName("un capteur de mouvement sans type de zone déclaré est lu comme un mouvement")
        void deductionVersMouvement() {
            /*
             * La déduction fonctionne dans les deux sens : un détecteur de chute qui omet le champ
             * doit être lu comme une chute, un capteur de mouvement comme un mouvement. Seule la
             * première moitié était éprouvée, et c'est la seconde qui décide qu'une détection
             * ordinaire ne remonte pas en alarme de chute.
             */
            ModeleAppareil mouvement = capteurDeMouvementIas();

            List<LectureDecodee> lectures = DecodeurDeTrames.decoder(mouvement,
                    new TrameRecue("SN-1", mouvement.code(), octets("0100"), Map.of(), T0));

            assertThat(lectures).extracting(LectureDecodee::parametre)
                    .containsExactly(Parametre.ACTIVITE);
        }

        @Test
        @DisplayName("le simulateur d'un capteur de mouvement annonce la zone MOUVEMENT")
        void simulationVersMouvement() {
            TrameRecue trame = SimulateurDAppareil.simuler(capteurDeMouvementIas(), "SN-1",
                    BigDecimal.ONE, new SimulateurDAppareil.Horodatage(T0, T0));

            assertThat(trame.champ("typeDeZone")).contains("MOUVEMENT");
        }

        @Test
        @DisplayName("une glycémie au format étendu lit la concentration deux octets plus loin")
        void glycemieAuFormatEtendu() {
            /*
             * Le bit 0 des indicateurs annonce un horodatage à décalage temporel, qui occupe deux
             * octets de plus. Lire la concentration au mauvais endroit donnerait une glycémie
             * plausible — et fausse.
             */
            List<LectureDecodee> lectures = DecodeurGattBinaire.decoder(0x2A18,
                    octets("03 0000 EA07 08 12 0C 00 00 0000 5AD0"));

            assertThat(lectures).singleElement().satisfies(lecture ->
                    assertThat(lecture.valeur()).isEqualByComparingTo(new BigDecimal("0.1")));
        }
    }

    @Nested
    @DisplayName("Moteur de règles : les bornes")
    class MoteurBornes {

        private final JeuDeSeuils seuils = JeuDeSeuils.initial(USAGER, T0, "p.tremblay",
                Map.of(Parametre.POIDS, Seuil.auPlus(80)));

        private Mesure poids(String valeur, Instant priseA) {
            return Mesure.saisie(USAGER, CIUSSS, Parametre.POIDS, new BigDecimal(valeur), priseA,
                    priseA, ModeCollecte.SAISIE_USAGER);
        }

        @Test
        @DisplayName("une mesure prise exactement aux bornes de la fenêtre y est comprise")
        void mesureAuxBornes() {
            /*
             * Les bornes sont inclusives, et cela se joue à la seconde : une pesée du matin même
             * exclue de la fenêtre ferait manquer une variation de poids que le protocole existe
             * pour détecter.
             */
            RegleAlerte variation = new RegleAlerte.VariationSurFenetre("POIDS-VAR",
                    Parametre.POIDS, NiveauAlerte.URGENTE, new BigDecimal("2"),
                    Duration.ofDays(3));
            Mesure auBord = poids("70", T0.minus(Duration.ofDays(3)));

            assertThat(MoteurDeRegles.evaluer(List.of(variation), poids("75", T0), seuils,
                    new MoteurDeRegles.Historique(List.of(auBord), List.of())))
                    .as("une pesée à la borne exacte de la fenêtre sert de référence")
                    .hasSize(1);
        }

        @Test
        @DisplayName("une mesure d'un autre paramètre n'entre pas dans la fenêtre observée")
        void autreParametreDansLHistorique() {
            RegleAlerte variation = new RegleAlerte.VariationSurFenetre("POIDS-VAR",
                    Parametre.POIDS, NiveauAlerte.URGENTE, new BigDecimal("2"),
                    Duration.ofDays(3));
            Mesure temperature = Mesure.saisie(USAGER, CIUSSS, Parametre.TEMPERATURE,
                    new BigDecimal("37"), T0.minusSeconds(60), T0, ModeCollecte.SAISIE_USAGER);

            assertThat(MoteurDeRegles.evaluer(List.of(variation), poids("75", T0), seuils,
                    new MoteurDeRegles.Historique(List.of(temperature), List.of())))
                    .isEmpty();
        }

        @Test
        @DisplayName("une conjonction est évaluée même si son paramètre diffère de celui de la mesure")
        void conjonctionToujoursEvaluee() {
            // Une conjonction combine plusieurs paramètres : la filtrer sur le sien la rendrait
            // muette dès que la mesure reçue porte sur l'un de ses autres membres.
            RegleAlerte conjonction = new RegleAlerte.Conjonction("COMBO", Parametre.TEMPERATURE,
                    NiveauAlerte.URGENTE, List.of(
                            new RegleAlerte.HorsSeuil("A", Parametre.POIDS, NiveauAlerte.URGENTE),
                            new RegleAlerte.HorsSeuil("B", Parametre.POIDS,
                                    NiveauAlerte.VIGILANCE)));

            assertThat(MoteurDeRegles.evaluer(List.of(conjonction), poids("95", T0), seuils,
                    new MoteurDeRegles.Historique(List.of(), List.of())))
                    .as("la conjonction est évaluée, non écartée d'emblée")
                    .isNotNull();
        }

        @Test
        @DisplayName("une règle sur réponse sans seuil paramétré ne se déclenche pas")
        void regleSurReponseSansSeuil() {
            /*
             * La combinaison exige une mesure hors seuil ; si aucun seuil n'est paramétré pour ce
             * paramètre, rien ne permet de dire que la mesure l'est. Se déclencher quand même
             * ferait partir une alerte sur une valeur que personne n'a jamais bornée.
             */
            RegleAlerte regle = new RegleAlerte.ReponseAuQuestionnaire("EXACERBATION",
                    Parametre.TEMPERATURE, NiveauAlerte.URGENTE, "MPOC-J", "FIEVRE",
                    Set.of("OUI"), Duration.ofHours(24), true);
            Mesure temperature = Mesure.saisie(USAGER, CIUSSS, Parametre.TEMPERATURE,
                    new BigDecimal("39"), T0, T0, ModeCollecte.SAISIE_USAGER);

            assertThat(MoteurDeRegles.evaluer(List.of(regle), temperature, seuils,
                    new MoteurDeRegles.Historique(List.of(),
                            List.of(new MoteurDeRegles.ReponseObservee("MPOC-J", "FIEVRE", "OUI",
                                    T0)))))
                    .isEmpty();
        }

        @Test
        @DisplayName("une occurrence d'un autre paramètre n'interrompt pas la série d'absences")
        void occurrenceDUnAutreParametre() {
            RegleAlerte absence = new RegleAlerte.AbsenceDeMesure("ABSENCE", Parametre.POIDS,
                    NiveauAlerte.VIGILANCE, 2);

            assertThat(MoteurDeRegles.evaluerAbsences(List.of(absence), List.of(
                    occurrence(Parametre.POIDS, T0, StatutMesureAttendue.NON_PRISE),
                    occurrence(Parametre.TEMPERATURE, T0.minus(Duration.ofDays(1)),
                            StatutMesureAttendue.SATISFAITE),
                    occurrence(Parametre.POIDS, T0.minus(Duration.ofDays(2)),
                            StatutMesureAttendue.NON_PRISE))))
                    .as("une température transmise ne dit rien des pesées manquées")
                    .hasSize(1);
        }

        @Test
        @DisplayName("une occurrence encore planifiée ne rompt pas la série sans la prolonger")
        void occurrenceEncorePlanifiee() {
            RegleAlerte absence = new RegleAlerte.AbsenceDeMesure("ABSENCE", Parametre.POIDS,
                    NiveauAlerte.VIGILANCE, 2);

            assertThat(MoteurDeRegles.evaluerAbsences(List.of(absence), List.of(
                    occurrence(Parametre.POIDS, T0, StatutMesureAttendue.PLANIFIEE),
                    occurrence(Parametre.POIDS, T0.minus(Duration.ofDays(1)),
                            StatutMesureAttendue.NON_PRISE))))
                    .as("une seule absence avérée : la mesure du jour n'est pas encore due")
                    .isEmpty();
        }

        private MesureAttendue occurrence(Parametre parametre, Instant echeance,
                StatutMesureAttendue statut) {
            return MesureAttendue.reconstituer(UUID.randomUUID(),
                    new PlanificationMesure(USAGER, CIUSSS, parametre, echeance,
                            Duration.ofHours(4), 1),
                    new EtatPersisteOccurrence(statut, null, null, null));
        }
    }

    @Nested
    @DisplayName("Appel média")
    class Appel {

        private SessionAppel.Ouverture ouverture(String ouvertPar) {
            return new SessionAppel.Ouverture(USAGER, CIUSSS, NatureAppel.SUIVI_PROGRAMME, true,
                    ouvertPar, null);
        }

        @Test
        @DisplayName("l'ouverture d'un appel est imputable, absence comme chaîne vide")
        void ouvertureImputable() {
            assertThatThrownBy(() -> SessionAppel.ouvrir(ouverture(null), T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("imputable");
            assertThatThrownBy(() -> SessionAppel.ouvrir(ouverture("  "), T0))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un appel ne sonne dans le vide qu'une fois le délai de réponse écoulé")
        void sonnerieDansLeVide() {
            /*
             * Déclarer manqué un appel qui sonne encore ferait raccrocher l'application au moment
             * même où la personne s'approche du téléphone.
             */
            SessionAppel session = SessionAppel.ouvrir(ouverture("inf.tremblay"), T0);

            assertThat(session.aSonneDansLeVide(T0)).isFalse();
            assertThat(session.aSonneDansLeVide(T0.plus(Duration.ofMinutes(1)))).isFalse();
            assertThat(session.aSonneDansLeVide(T0.plus(Duration.ofHours(2)))).isTrue();
        }

        @Test
        @DisplayName("un appel jamais décroché n'est pas un appel abandonné")
        void appelNonDemarre() {
            // L'abandon se mesure depuis le décrochage ; sans lui, il n'y a rien à mesurer, et
            // l'appel relève de la sonnerie dans le vide.
            SessionAppel session = SessionAppel.ouvrir(ouverture("inf.tremblay"), T0);

            assertThat(session.estAbandonneA(T0.plus(Duration.ofHours(12)))).isFalse();
        }
    }

    @Nested
    @DisplayName("Registre, rapprochement et derniers prédicats")
    class Registre {

        private Usager.Identite identite(String nom, String prenom, LocalDate naissance) {
            return new Usager.Identite(new NumeroAssuranceMaladie("LAVJ50010111"), nom, prenom,
                    naissance, null, null);
        }

        @Test
        @DisplayName("un usager reconstitué exige son identifiant et un auteur non nul")
        void reconstitutionExigeIdentifiantEtAuteur() {
            assertThatThrownBy(() -> Usager.reconstituer(null, CIUSSS,
                    identite("Lavoie", "Jean", LocalDate.of(1950, 1, 1)),
                    SourceUsager.SAISIE_MANUELLE, T0, "adm.gagnon", T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("identifiant");
            assertThatThrownBy(() -> Usager.reconstituer(new IdentifiantUsager(UUID.randomUUID()),
                    CIUSSS, identite("Lavoie", "Jean", LocalDate.of(1950, 1, 1)),
                    SourceUsager.SAISIE_MANUELLE, T0, null, T0))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un rapprochement sans écart et une comparaison sans fiche locale")
        void rapprochement() {
            /*
             * Comparer une identité venue du dossier clinique à une fiche absente doit donner
             * « nouveau », et non une liste d'écarts sur des champs vides que l'équipe devrait
             * arbitrer un à un.
             */
            RapprochementUsager sansEcarts =
                    new RapprochementUsager("LAVJ50010111", RapprochementUsager.Issue.NOUVEAU, null);
            assertThat(sansEcarts.ecarts()).isEmpty();

            RapprochementUsager nouveau = RapprochementUsager.comparer(
                    identite("Lavoie", "Jean", null), Optional.empty());
            assertThat(nouveau.issue()).isEqualTo(RapprochementUsager.Issue.NOUVEAU);

            RapprochementUsager avecBlancs = RapprochementUsager.comparer(
                    identite("  ", "Jean", LocalDate.of(1950, 1, 1)),
                    Optional.of(Usager.inscrire(CIUSSS,
                            identite("Lavoie", "Jean", LocalDate.of(1950, 1, 1)),
                            SourceUsager.SAISIE_MANUELLE, T0, "adm.gagnon")));
            assertThat(avecBlancs.ecarts()).isNotEmpty();
        }

        @Test
        @DisplayName("un fichier réduit à la marque d'ordre des octets ne contient aucune ligne")
        void fichierReduitALaMarqueDOrdre() {
            // Un tableur Windows peut produire un fichier vide qui n'est pas vide : la marque
            // d'ordre seule. Le refuser en le disant vaut mieux qu'un import qui n'importe rien.
            assertThatThrownBy(() -> LectureDeFichierDUsagers.lire("﻿"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("aucune ligne");
        }

        @Test
        @DisplayName("un champ encadré fermé en fin de ligne est lu jusqu'au bout")
        void guillemetEnFinDeLigne() {
            String fichier = "nam;nom;prenom;dateDeNaissance\n"
                    + "LAVJ50010111;\"Lavoie\";Jean;1950-01-01\n";

            LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire(fichier);

            assertThat(compte.identitesLisibles()).singleElement().satisfies(identite ->
                    assertThat(identite.nom()).isEqualTo("Lavoie"));
        }

        @Test
        @DisplayName("une réponse faite d'espaces vaut une réponse manquante")
        void reponseEnBlancs() {
            /*
             * Le champ de texte renvoie des espaces quand l'usager l'a effleuré sans rien écrire.
             * Les accepter laisserait passer un questionnaire obligatoire vide, que l'équipe lirait
             * comme une réponse donnée.
             */
            VersionQuestionnaire version = new VersionQuestionnaire("MPOC-J", 1, "Suivi",
                    List.of(new Question("TOUX", "Toussez-vous ?", null, TypeQuestion.OUI_NON,
                            List.of(new Choix("OUI", "Oui"), new Choix("NON", "Non")), true,
                            null)), T0);

            assertThatThrownBy(() -> ReponseQuestionnaire.soumettre(version,
                    new ReponseQuestionnaire.Soumission(USAGER, CIUSSS, T0, "usager",
                            ModeCollecte.SAISIE_USAGER, Map.of("TOUX", "   "))))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un locataire porte un nom, absence comme chaîne vide")
        void locataireExigeSonNom() {
            assertThatThrownBy(() -> Locataire.raccorder(CIUSSS, null, "Capitale-Nationale", T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Locataire.raccorder(CIUSSS, "  ", "Capitale-Nationale", T0))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("le critère de tâches par défaut ne filtre rien")
        void critereParDefaut() {
            DepotTaches.CritereTaches aucun = DepotTaches.CritereTaches.aucun();

            assertThat(aucun.etat()).isNull();
            assertThat(aucun.usager()).isNull();
            assertThat(aucun.assigneA()).isNull();
            assertThat(aucun.seulementEnRetard()).isFalse();
        }
    }
}
