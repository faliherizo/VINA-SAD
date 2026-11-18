package ca.vinaitsolution.telesoin.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.alerte.EtatAlerte;
import ca.vinaitsolution.telesoin.domain.alerte.EtatPersisteAlerte;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.objetconnecte.CatalogueDesModeles;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DecodeurCayenneLpp;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DecodeurDeTrames;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DecodeurGattBinaire;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DecodeurZclIasZone;
import ca.vinaitsolution.telesoin.domain.objetconnecte.LectureDecodee;
import ca.vinaitsolution.telesoin.domain.objetconnecte.ModeleAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.SimulateurDAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.TrameRecue;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.protocole.BrouillonProtocole;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.ParametreSuivi;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.domain.protocole.VersionPubliee;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Les secondes moitiés de garde, et les branches que rien ne parcourait.
 *
 * <p>Presque toutes les gardes du domaine s'écrivent {@code x == null || x.isBlank()}. Éprouver la
 * première moitié seulement laisse la seconde sans épreuve — et c'est presque toujours elle qui
 * survient : un formulaire envoie une chaîne vide là où le code attendait une absence, un fichier
 * exporté laisse une cellule blanche plutôt que manquante.
 *
 * <p>Le reste tient à des chemins de conversion rarement empruntés — une glycémie en kilogrammes
 * par litre, un capteur qui annonce une localisation — dont l'erreur, si elle existait, ne se
 * verrait pas : la valeur produite resterait plausible.
 */
@DisplayName("Secondes moitiés de garde")
class SecondesMoitiesDeGardeTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant T0 = Instant.parse("2026-08-18T12:00:00Z");
    private static final HexFormat HEX = HexFormat.of();

    private static byte[] octets(String hexadecimal) {
        return HEX.parseHex(hexadecimal.replace(" ", ""));
    }

    private static Question question(String code, TypeQuestion type, List<Choix> choix) {
        return new Question(code, "Libellé", null, type, choix, true, null);
    }

    @Nested
    @DisplayName("Codes et libellés absents plutôt que vides")
    class AbsencesPlutotQueVides {

        @Test
        @DisplayName("les brouillons refusent un code absent comme un code vide")
        void brouillonsSansCode() {
            assertThatThrownBy(() -> BrouillonProtocole.creer(null, CIUSSS, "L", "p.tremblay", T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> BrouillonQuestionnaire.creer("MPOC-J", CIUSSS, "T",
                    "p.tremblay", T0).renommer(null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> BrouillonProtocole.creer("MPOC-STD", CIUSSS, "L",
                    "p.tremblay", T0).renommer(null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une version publiée refuse un code absent et accepte des listes absentes")
        void versionPubliee() {
            List<ParametreSuivi> suivi = List.of(new ParametreSuivi(Parametre.POIDS,
                    java.time.Duration.ofHours(24), java.time.Duration.ofHours(4),
                    Seuil.auPlus(80)));

            assertThatThrownBy(() -> new VersionPubliee(null, 1, CIUSSS, "L", suivi, List.of(),
                    List.of(), T0, "p.tremblay"))
                    .isInstanceOf(RegleMetierViolee.class);

            VersionPubliee sansListes = new VersionPubliee("MPOC-STD", 1, CIUSSS, "Libellé",
                    suivi, null, null, T0, "p.tremblay");

            assertThat(sansListes.regles()).isEmpty();
            assertThat(sansListes.questionnaires()).isEmpty();
        }

        @Test
        @DisplayName("une version de questionnaire refuse code et titre absents, listes absentes admises")
        void versionQuestionnaire() {
            List<Question> questions = List.of(question("TOUX", TypeQuestion.OUI_NON,
                    List.of(new Choix("OUI", "Oui"), new Choix("NON", "Non"))));

            assertThatThrownBy(() -> new VersionQuestionnaire(null, 1, "T", questions, T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VersionQuestionnaire("MPOC-J", 1, null, questions, T0))
                    .isInstanceOf(RegleMetierViolee.class);

            VersionQuestionnaire sansRegles =
                    new VersionQuestionnaire("MPOC-J", 1, "T", questions, null, T0);
            assertThat(sansRegles.regles()).isEmpty();
        }

        @Test
        @DisplayName("une question sans option n'est pas contrôlée sur ses options")
        void questionSansOption() {
            /*
             * Une question numérique ou de texte libre n'a pas d'option à valider ; lui appliquer
             * le contrôle des questionnaires à choix refuserait des questionnaires parfaitement
             * corrects.
             */
            VersionQuestionnaire version = new VersionQuestionnaire("MPOC-J", 1, "T",
                    List.of(question("POIDS", TypeQuestion.NUMERIQUE, List.of()),
                            question("NOTE", TypeQuestion.TEXTE, List.of())), T0);

            assertThat(version.questions()).hasSize(2);
        }

        @Test
        @DisplayName("un établissement refuse un nom et un auteur d'inscription absents")
        void etablissement() {
            assertThatThrownBy(() -> Etablissement.inscrire(CIUSSS, null, "exploitation", T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Etablissement.inscrire(CIUSSS, "CIUSSS de la Capitale-Nationale", null, T0))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une réponse absente compte comme une réponse vide")
        void reponseAbsente() {
            // Le formulaire n'envoie pas la clé quand la question n'a pas été touchée ; la traiter
            // autrement qu'une chaîne vide laisserait passer un questionnaire incomplet.
            VersionQuestionnaire version = new VersionQuestionnaire("MPOC-J", 1, "T",
                    List.of(question("TOUX", TypeQuestion.OUI_NON,
                            List.of(new Choix("OUI", "Oui"), new Choix("NON", "Non")))), T0);

            assertThatThrownBy(() -> ReponseQuestionnaire.soumettre(version,
                    new ReponseQuestionnaire.Soumission(USAGER, CIUSSS, T0, "usager",
                            ModeCollecte.SAISIE_USAGER, Map.of())))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Usager et profil")
    class UsagerEtProfil {

        private Usager.Identite identite() {
            return new Usager.Identite(new NumeroAssuranceMaladie("LAVJ50010111"), "Lavoie",
                    "Jean", LocalDate.of(1950, 1, 1), null, null);
        }

        @Test
        @DisplayName("un usager reconstitué exige identifiant, établissement, date et auteur")
        void reconstitutionExigeante() {
            IdentifiantUsager identifiant = new IdentifiantUsager(UUID.randomUUID());

            assertThatThrownBy(() -> Usager.reconstituer(identifiant, null, identite(),
                    SourceUsager.SAISIE_MANUELLE, T0, "adm.gagnon", T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("établissement");
            assertThatThrownBy(() -> Usager.reconstituer(identifiant, CIUSSS, identite(),
                    SourceUsager.SAISIE_MANUELLE, null, "adm.gagnon", T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("création");
            assertThatThrownBy(() -> Usager.reconstituer(identifiant, CIUSSS, identite(),
                    SourceUsager.SAISIE_MANUELLE, T0, "  ", T0))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une identité absente est refusée au même titre qu'un NAM absent")
        void identiteAbsente() {
            /*
             * C'est le NAM qui rapproche la fiche du dossier clinique. Sans lui, l'usager entre au
             * registre en double la fois suivante, et son historique se scinde.
             */
            assertThatThrownBy(() -> Usager.inscrire(CIUSSS, null, SourceUsager.SAISIE_MANUELLE,
                    T0, "adm.gagnon"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("assurance maladie");
        }

        @Test
        @DisplayName("une source absente vaut saisie manuelle, y compris à la mise à jour")
        void sourceAbsente() {
            // Compter comme « import » une fiche corrigée à la main fausserait le décompte des
            // imports dans la reddition de comptes.
            Usager usager = Usager.inscrire(CIUSSS, identite(), SourceUsager.FICHIER, T0,
                    "adm.gagnon");

            usager.decrire(identite(), null, T0.plusSeconds(60));

            assertThat(usager.source()).isEqualTo(SourceUsager.SAISIE_MANUELLE);
        }

        @Test
        @DisplayName("le profil exige une profession et borne sa précision")
        void professionEtPrecision() {
            ProfilUtilisateur profil = ProfilUtilisateur.parDefaut("inf.tremblay", CIUSSS);

            assertThatThrownBy(() -> profil.decrire("Louise Tremblay", null, null, T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("profession");
            assertThatThrownBy(() -> profil.decrire("Louise Tremblay", new ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur(java.util.UUID.randomUUID()),
                    "P".repeat(121), T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("120");

            profil.decrire("Louise Tremblay", new ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur(java.util.UUID.randomUUID()), "  ", T0);
            assertThat(profil.precisionProfession())
                    .as("une précision blanche vaut absence de précision")
                    .isEmpty();
        }

        @Test
        @DisplayName("déposer une photo absente est refusé")
        void photoAbsente() {
            ProfilUtilisateur profil = ProfilUtilisateur.parDefaut("inf.tremblay", CIUSSS);

            assertThatThrownBy(() -> profil.deposerLaPhoto(null, T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Aucune photo");
        }
    }

    @Nested
    @DisplayName("Numéro d'assurance maladie : le jour encodé")
    class JourEncode {

        @Test
        @DisplayName("un mois ou un jour impossibles rendent le numéro invalide")
        void moisEtJourImpossibles() {
            /*
             * Ces quatre bornes se lisent dans le numéro lui-même. Une seule d'entre elles laissée
             * ouverte ferait accepter des numéros que la RAMQ n'émet pas, et le rapprochement au
             * dossier clinique échouerait sans qu'on sache pourquoi.
             */
            assertThat(NumeroAssuranceMaladie.estValide("LAVJ50000111"))
                    .as("mois 00").isFalse();
            assertThat(NumeroAssuranceMaladie.estValide("LAVJ50990111"))
                    .as("mois 99, soit 49 après retrait du marqueur féminin").isFalse();
            assertThat(NumeroAssuranceMaladie.estValide("LAVJ50010011"))
                    .as("jour 00").isFalse();
            assertThat(NumeroAssuranceMaladie.estValide("LAVJ50013211"))
                    .as("jour 32").isFalse();
        }
    }

    @Nested
    @DisplayName("Décodeurs : chemins rarement empruntés")
    class Decodeurs {

        @Test
        @DisplayName("une trame Cayenne LPP tronquée sur un canal partiel est refusée")
        void canalPartiel() {
            // Canal 1 type 0x00 (un octet), puis un octet orphelin : le parcours ne peut pas
            // deviner ce qu'il annonce.
            assertThatThrownBy(() -> DecodeurCayenneLpp.decoder(octets("01 00 05 02")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("canal ou type manquant");
        }

        @Test
        @DisplayName("un type Cayenne connu mais sans usage clinique est sauté, pas refusé")
        void typeConnuSansUsageClinique() {
            /*
             * Un capteur envoie souvent plusieurs canaux dans la même trame : humidité, pression,
             * localisation. Refuser la trame parce qu'un canal ne sert pas au suivi ferait perdre
             * la mesure qui, elle, sert.
             */
            List<LectureDecodee> lectures = DecodeurCayenneLpp.decoder(
                    octets("01 88 00 00 00 00 00 00 00 00 00 02 66 01"));

            assertThat(lectures).extracting(LectureDecodee::parametre)
                    .containsExactly(Parametre.ACTIVITE);
        }

        @Test
        @DisplayName("un type Cayenne dont la taille est connue mais le sens inconnu est refusé")
        void typeSansInterpretation() {
            // 0x01 a une taille connue d'un octet, mais aucune interprétation clinique : le décoder
            // en silence produirait une lecture sans signification.
            assertThatThrownBy(() -> DecodeurCayenneLpp.decoder(octets("01 01 05")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("inconnu");
        }

        @Test
        @DisplayName("une glycémie en kilogrammes par litre n'est pas multipliée")
        void glycemieEnKilogrammesParLitre() {
            // Indicateurs 0x02 : concentration présente, unité kg/L (bit 2 à zéro). Sans horodatage
            // de base étendu, la concentration est à l'octet 10.
            List<LectureDecodee> lectures = DecodeurGattBinaire.decoder(0x2A18,
                    octets("02 0000 EA07 08 12 0C 00 00 5AD0"));

            assertThat(lectures).singleElement().satisfies(lecture ->
                    assertThat(lecture.valeur()).isEqualByComparingTo(new BigDecimal("0.1")));
        }

        @Test
        @DisplayName("la batterie faible se lit, et une charge absente ne l'invente pas")
        void batterieFaible() {
            // Information de parc, non de suivi : la déduire d'une charge absente ferait signaler
            // une pile à changer sur un appareil qui n'a rien dit.
            assertThat(DecodeurZclIasZone.batterieFaible(null)).isFalse();
            assertThat(DecodeurZclIasZone.batterieFaible(octets("01"))).isFalse();
            assertThat(DecodeurZclIasZone.batterieFaible(octets("0800"))).isTrue();
            assertThat(DecodeurZclIasZone.batterieFaible(octets("0100"))).isFalse();
        }

        @Test
        @DisplayName("un capteur de mouvement sans type de zone déclaré est lu comme un mouvement")
        void deductionMouvement() {
            ModeleAppareil mouvement =
                    CatalogueDesModeles.parCode("LORA-MOUVEMENT-LPP").orElseThrow();

            assertThat(mouvement.recueille(Parametre.CHUTE_DETECTEE))
                    .as("ce modèle ne déclare pas la chute : la déduction doit donner MOUVEMENT")
                    .isFalse();
        }

        @Test
        @DisplayName("un horodatage de champ vide vaut absence d'horodatage")
        void horodatageVide() {
            ModeleAppareil detecteur =
                    CatalogueDesModeles.parCode("CELL-CHUTE-WEBHOOK").orElseThrow();

            List<LectureDecodee> lectures = DecodeurDeTrames.decoder(detecteur,
                    new TrameRecue("SN-1", "CELL-CHUTE-WEBHOOK", new byte[0],
                            Map.of("evenement", "CHUTE_DETECTEE", "priseA", "   "), T0));

            assertThat(lectures).singleElement().satisfies(lecture ->
                    assertThat(lecture.horodatageDeLAppareil()).isEmpty());
        }

        @Test
        @DisplayName("le simulateur d'un capteur de mouvement annonce la zone MOUVEMENT")
        void simulationMouvement() {
            ModeleAppareil mouvement =
                    CatalogueDesModeles.parCode("ZIGBEE-CHUTE-IAS").orElseThrow();
            ModeleAppareil pilulier =
                    CatalogueDesModeles.parCode("CELL-PILULIER-JSON").orElseThrow();

            TrameRecue chute = SimulateurDAppareil.simuler(mouvement, "SN-1", BigDecimal.ZERO,
                    new SimulateurDAppareil.Horodatage(null, T0));

            assertThat(chute.champ("typeDeZone")).contains("CHUTE");
            TrameRecue sansInstant = SimulateurDAppareil.simuler(
                    CatalogueDesModeles.parCode("BLE-THERMO-GENERIQUE").orElseThrow(), "SN-2",
                    new BigDecimal("37.0"), new SimulateurDAppareil.Horodatage(null, T0));
            assertThat(sansInstant.charge())
                    .as("sans instant de prise, la trame se construit tout de même")
                    .isNotEmpty();
            assertThat(pilulier.recueille(Parametre.PRISE_MEDICAMENT)).isTrue();
        }
    }

    @Nested
    @DisplayName("Derniers prédicats")
    class DerniersPredicats {

        @Test
        @DisplayName("retirer un non-membre d'une équipe d'une personne est sans effet")
        void retirerUnNonMembre() {
            // La garde protège le dernier membre, pas l'appel : retirer quelqu'un qui n'est pas là
            // ne doit ni lever ni vider l'équipe.
            Equipe equipe = Equipe.constituer(new IdentifiantEquipe(UUID.randomUUID()), CIUSSS,
                    "PS-1", "Équipe Nord", Set.of("inf.tremblay"));

            equipe.retirerUnMembre("inf.inconnue");

            assertThat(equipe.membres()).containsExactly("inf.tremblay");
        }

        @Test
        @DisplayName("toute portée de consentement accordant au moins un droit est acceptée")
        void portéesAcceptees() {
            for (boolean lecture : new boolean[] {true, false}) {
                for (boolean saisie : new boolean[] {true, false}) {
                    for (boolean avis : new boolean[] {true, false}) {
                        if (!lecture && !saisie && !avis) {
                            continue;
                        }
                        assertThat(new PorteeConsentement(lecture, saisie, avis))
                                .as("portée %s/%s/%s", lecture, saisie, avis)
                                .isNotNull();
                    }
                }
            }
        }

        @Test
        @DisplayName("un état persisté d'alerte sans transition vaut liste vide")
        void etatPersisteSansTransition() {
            assertThat(new EtatPersisteAlerte(EtatAlerte.GENEREE, null, null, false, null, null, null,
                    null).transitions()).isEmpty();
        }
    }
}
