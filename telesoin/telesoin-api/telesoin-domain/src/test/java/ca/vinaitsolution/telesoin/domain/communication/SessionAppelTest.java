package ca.vinaitsolution.telesoin.domain.communication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.Map;
import java.util.TreeMap;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Invariantes de la session d'appel (section 10.6 de l'avis).
 *
 * <p>Deux propriétés y sont éprouvées plus soigneusement que les autres, parce qu'elles ne se
 * rattrapent pas :
 *
 * <ul>
 *   <li>la <strong>durée</strong> ne court qu'à partir du moment où deux personnes peuvent se
 *       parler. La compter depuis l'ouverture gonflerait chaque appel du temps de sonnerie, et la
 *       charge d'intervention mesurée serait fausse dans le sens qui arrange ;</li>
 *   <li>un appel non rejoint est <strong>manqué</strong>, jamais terminé. Les confondre effacerait
 *       le signal d'un usager devenu injoignable — précisément ce qu'un télésuivi doit repérer.</li>
 * </ul>
 */
@DisplayName("Session d'appel")
class SessionAppelTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement SQ_CN =
            IdentifiantEtablissement.capitaleNationale();
    private static final Instant OUVERT_A = Instant.parse("2026-08-18T09:00:00Z");

    /** Valeurs du référentiel « nature-d-appel » : le domaine n'en connaît que l'identifiant. */
    private static final IdentifiantValeur SUIVI_PROGRAMME = new IdentifiantValeur(new UUID(0xC, 1));
    private static final IdentifiantValeur REPONSE_A_UNE_ALERTE = new IdentifiantValeur(new UUID(0xC, 2));
    private static final IdentifiantValeur DEMANDE_DE_LUSAGER = new IdentifiantValeur(new UUID(0xC, 3));
    private static final IdentifiantValeur ACCOMPAGNEMENT = new IdentifiantValeur(new UUID(0xC, 4));

    private static ValeurDeReferentiel nature(String code, Map<String, String> attributs) {
        return new ValeurDeReferentiel(new IdentifiantValeur(UUID.randomUUID()), SQ_CN,
                SessionAppel.REFERENTIEL_DE_LA_NATURE, code, Libelles.francais(code), 0, true, null,
                new TreeMap<>(attributs), null);
    }

    private static SessionAppel ouvrir(IdentifiantValeur nature, boolean avecVideo) {
        return SessionAppel.ouvrir(new SessionAppel.Ouverture(USAGER, SQ_CN, nature, avecVideo,
                "inf.tremblay", null), OUVERT_A);
    }

    @Nested
    @DisplayName("Ouverture")
    class Ouvertures {

        @Test
        @DisplayName("porte son usager, sa nature et l'auteur, qui en est le premier participant")
        void ouvertureNominale() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, true);

            assertThat(appel.etat()).isEqualTo(EtatAppel.OUVERT);
            assertThat(appel.usager()).isEqualTo(USAGER);
            assertThat(appel.etablissement()).isEqualTo(SQ_CN);
            assertThat(appel.nature()).isEqualTo(SUIVI_PROGRAMME);
            assertThat(appel.avecVideo()).isTrue();
            assertThat(appel.ouvertPar()).isEqualTo("inf.tremblay");
            assertThat(appel.ouvertA()).isEqualTo(OUVERT_A);
            assertThat(appel.participants()).containsExactly("inf.tremblay");
            assertThat(appel.alerteLiee()).isEmpty();
            assertThat(appel.duree()).isEmpty();
        }

        @Test
        @DisplayName("rattache l'alerte qui l'a motivé, lorsqu'il y en a une")
        void appelSurAlerte() {
            UUID alerte = UUID.randomUUID();

            SessionAppel appel = SessionAppel.ouvrir(new SessionAppel.Ouverture(USAGER, SQ_CN,
                    REPONSE_A_UNE_ALERTE, false, "inf.tremblay", alerte), OUVERT_A);

            assertThat(appel.alerteLiee()).contains(alerte);
            assertThat(appel.avecVideo()).isFalse();
        }

        @Test
        @DisplayName("refuse un appel sans usager, sans établissement, sans nature ou sans auteur")
        void champsObligatoires() {
            assertThatThrownBy(() -> SessionAppel.ouvrir(new SessionAppel.Ouverture(null, SQ_CN,
                    SUIVI_PROGRAMME, true, "a", null), OUVERT_A))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("journalisable à aucun dossier");
            assertThatThrownBy(() -> SessionAppel.ouvrir(new SessionAppel.Ouverture(USAGER, null,
                    SUIVI_PROGRAMME, true, "a", null), OUVERT_A))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> SessionAppel.ouvrir(new SessionAppel.Ouverture(USAGER, SQ_CN,
                    null, true, "a", null), OUVERT_A))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("nature");
            assertThatThrownBy(() -> SessionAppel.ouvrir(new SessionAppel.Ouverture(USAGER, SQ_CN,
                    SUIVI_PROGRAMME, true, " ", null), OUVERT_A))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("imputable");
            assertThatThrownBy(() -> SessionAppel.ouvrir(null, OUVERT_A))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("dérive un nom de salle qui n'apprend rien au serveur média")
        void nomDeSalleOpaque() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, true);

            assertThat(appel.nomDeSalle())
                    .startsWith("appel-")
                    .contains(appel.identifiant().toString())
                    .as("ni usager, ni établissement, ni motif ne doivent transiter par la salle")
                    .doesNotContain(USAGER.toString())
                    .doesNotContain(SQ_CN.code());
        }
    }

    @Nested
    @DisplayName("Déroulement")
    class Deroulement {

        @Test
        @DisplayName("passe en cours au second participant, non à l'ouverture")
        void debutDeLaConversation() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, true);
            Instant reponse = OUVERT_A.plus(Duration.ofSeconds(20));

            appel.rejoindre("inf.tremblay", reponse);
            assertThat(appel.etat())
                    .as("l'appelant seul dans la salle ne converse avec personne")
                    .isEqualTo(EtatAppel.OUVERT);

            appel.rejoindre(USAGER.toString(), reponse);
            assertThat(appel.etat()).isEqualTo(EtatAppel.EN_COURS);
            assertThat(appel.demarreA()).contains(reponse);
        }

        @Test
        @DisplayName("mesure la durée depuis le premier échange, non depuis la sonnerie")
        void dureeDeLaConversation() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, true);
            Instant reponse = OUVERT_A.plus(Duration.ofSeconds(30));
            Instant raccroche = reponse.plus(Duration.ofMinutes(12));

            appel.rejoindre(USAGER.toString(), reponse);
            appel.terminer(raccroche);

            assertThat(appel.duree())
                    .as("compter la sonnerie gonflerait chaque appel de la charge mesurée")
                    .contains(Duration.ofMinutes(12));
            assertThat(appel.termineA()).contains(raccroche);
        }

        @Test
        @DisplayName("accueille un proche aidant, et plafonne le nombre de participants")
        void plafondDeParticipants() {
            SessionAppel appel = ouvrir(ACCOMPAGNEMENT, true);
            Instant maintenant = OUVERT_A.plus(Duration.ofSeconds(10));

            appel.rejoindre(USAGER.toString(), maintenant);
            appel.rejoindre("proche.aidant", maintenant);
            assertThat(appel.participants()).hasSize(3);
            assertThat(appel.compte("proche.aidant")).isTrue();

            for (int rang = 4; rang <= SessionAppel.PARTICIPANTS_MAXIMUM; rang++) {
                appel.rejoindre("participant" + rang, maintenant);
            }

            assertThatThrownBy(() -> appel.rejoindre("un.de.trop", maintenant))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("pas plus de 6");
        }

        @Test
        @DisplayName("laisse un participant déjà présent revenir sans compter deux fois")
        void reconnexion() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, true);
            Instant maintenant = OUVERT_A.plus(Duration.ofSeconds(10));

            appel.rejoindre(USAGER.toString(), maintenant);
            appel.quitter(USAGER.toString(), maintenant);
            appel.rejoindre(USAGER.toString(), maintenant.plus(Duration.ofSeconds(5)));

            assertThat(appel.participants()).hasSize(2);
        }

        @Test
        @DisplayName("refuse un participant sans identité")
        void participantAnonyme() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, true);

            assertThatThrownBy(() -> appel.rejoindre(" ", OUVERT_A))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> appel.rejoindre(null, OUVERT_A))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Appel laissé sans suite")
    class SansSuite {

        @Test
        @DisplayName("le dernier sortant d'une conversation la termine")
        void dernierSortantTermine() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, true);
            Instant debut = OUVERT_A.plus(Duration.ofSeconds(10));
            appel.rejoindre(USAGER.toString(), debut);

            Instant fin = debut.plus(Duration.ofMinutes(12));
            appel.quitter(USAGER.toString(), fin);
            appel.quitter("inf.tremblay", fin);

            // Un salon vide n'est pas une conversation qui continue : il le restait, donc
            // rejoignable, et le téléphone de l'usager annonçait un appel longtemps après.
            assertThat(appel.etat()).isEqualTo(EtatAppel.TERMINE);
            assertThat(appel.estRejoignableA(fin)).isFalse();
            assertThat(appel.duree()).contains(Duration.ofMinutes(12));
        }

        @Test
        @DisplayName("l'appelant qui renonce avant toute réponse annule — il ne manque pas l'usager")
        void appelantQuiRenonceAnnule() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, true);

            appel.quitter("inf.tremblay", OUVERT_A.plus(Duration.ofSeconds(20)));

            // « Manqué » désignerait un usager injoignable : ce serait fabriquer un signal
            // d'alerte à partir d'un appelant qui a changé d'avis.
            assertThat(appel.etat()).isEqualTo(EtatAppel.ANNULE);
            assertThat(appel.duree()).isEmpty();
        }

        @Test
        @DisplayName("une conversation restée en cours cesse d'être rejoignable au bout du temps maximal")
        void conversationAbandonnee() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, true);
            Instant debut = OUVERT_A.plus(Duration.ofSeconds(10));
            appel.rejoindre(USAGER.toString(), debut);

            Instant pendant = debut.plus(SessionAppel.DUREE_MAXIMALE).minusSeconds(1);
            assertThat(appel.estAbandonneA(pendant)).isFalse();
            assertThat(appel.estRejoignableA(pendant)).isTrue();

            Instant apres = debut.plus(SessionAppel.DUREE_MAXIMALE);
            assertThat(appel.estAbandonneA(apres)).isTrue();
            assertThat(appel.estRejoignableA(apres)).isFalse();
        }

        @Test
        @DisplayName("un appel qui sonne encore n'est jamais réputé abandonné")
        void sonnerieNestPasAbandon() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, true);

            // L'abandon se mesure depuis le décroché : sans décroché, la question ne se pose pas,
            // et c'est le délai de réponse qui tranche.
            assertThat(appel.estAbandonneA(OUVERT_A.plus(Duration.ofHours(9)))).isFalse();
            assertThat(appel.aSonneDansLeVide(OUVERT_A.plus(Duration.ofHours(9)))).isTrue();
        }

        @Test
        @DisplayName("un participant qui sort d'un appel déjà clos ne le rouvre ni ne le retermine")
        void sortieApresCloture() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, true);
            Instant debut = OUVERT_A.plus(Duration.ofSeconds(10));
            appel.rejoindre(USAGER.toString(), debut);
            Instant fin = debut.plus(Duration.ofMinutes(3));
            appel.terminer(fin);

            appel.quitter(USAGER.toString(), fin.plusSeconds(30));
            appel.quitter("inf.tremblay", fin.plusSeconds(30));

            assertThat(appel.etat()).isEqualTo(EtatAppel.TERMINE);
            assertThat(appel.duree()).contains(Duration.ofMinutes(3));
        }
    }

    @Nested
    @DisplayName("Appel manqué")
    class AppelsManques {

        @Test
        @DisplayName("se distingue d'un appel terminé")
        void manqueNestPasTermine() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, false);

            appel.marquerManque(OUVERT_A.plus(SessionAppel.DELAI_DE_REPONSE));

            assertThat(appel.etat()).isEqualTo(EtatAppel.MANQUE);
            assertThat(appel.duree())
                    .as("un appel manqué n'a pas duré zéro seconde : il n'a pas duré")
                    .isEmpty();
        }

        @Test
        @DisplayName("ne se constate pas tant que l'appel sonne encore")
        void delaiDeReponse() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, false);

            assertThatThrownBy(() -> appel.marquerManque(OUVERT_A.plus(Duration.ofSeconds(30))))
                    .as("marquer manqué trop tôt ne mesurerait que l'impatience de l'appelant")
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("sonne encore");
        }

        @Test
        @DisplayName("ne se constate plus une fois la conversation engagée")
        void conversationEngagee() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, false);
            appel.rejoindre(USAGER.toString(), OUVERT_A.plus(Duration.ofSeconds(10)));

            assertThatThrownBy(() -> appel.marquerManque(OUVERT_A.plus(Duration.ofMinutes(5))))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("interdite");
        }
    }

    @Nested
    @DisplayName("Appel refusé (US-633)")
    class AppelsRefuses {

        @Test
        @DisplayName("le correspondant décline l'appel qui sonne : il est refusé, ni manqué ni annulé, et sans durée")
        void refusDuCorrespondant() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, true);
            Instant refuseA = OUVERT_A.plus(Duration.ofSeconds(8));

            appel.refuser(USAGER.toString(), refuseA);

            assertThat(appel.etat()).isEqualTo(EtatAppel.REFUSE);
            assertThat(appel.termineA()).contains(refuseA);
            assertThat(appel.duree()).isEmpty();
            assertThat(appel.estRejoignableA(refuseA)).isFalse();
        }

        @Test
        @DisplayName("l'appelant ne refuse pas son propre appel, et un anonyme ne refuse rien")
        void seulUnCorrespondantRefuse() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, true);

            assertThatThrownBy(() -> appel.refuser("inf.tremblay", OUVERT_A))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("l'appelant l'annule");
            assertThatThrownBy(() -> appel.refuser(" ", OUVERT_A)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> appel.refuser(null, OUVERT_A)).isInstanceOf(RegleMetierViolee.class);
            assertThat(appel.etat()).isEqualTo(EtatAppel.OUVERT);
        }

        @Test
        @DisplayName("raccrocher pendant la sonnerie annule l'appel; raccrocher une conversation la termine")
        void raccrocherSelonLEtat() {
            SessionAppel sonne = ouvrir(SUIVI_PROGRAMME, true);
            sonne.raccrocher(OUVERT_A.plus(Duration.ofSeconds(6)));
            assertThat(sonne.etat()).isEqualTo(EtatAppel.ANNULE);
            assertThat(sonne.termineA()).contains(OUVERT_A.plus(Duration.ofSeconds(6)));

            SessionAppel engage = ouvrir(SUIVI_PROGRAMME, true);
            engage.rejoindre(USAGER.toString(), OUVERT_A.plus(Duration.ofSeconds(5)));
            engage.raccrocher(OUVERT_A.plus(Duration.ofMinutes(3)));
            assertThat(engage.etat()).isEqualTo(EtatAppel.TERMINE);
            assertThat(engage.duree()).isPresent();

            assertThatThrownBy(() -> engage.raccrocher(OUVERT_A.plus(Duration.ofMinutes(4))))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une conversation engagée ne se refuse plus : elle se termine")
        void conversationEngageeNeSeRefusePas() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, true);
            appel.rejoindre(USAGER.toString(), OUVERT_A.plus(Duration.ofSeconds(5)));

            assertThatThrownBy(() -> appel.refuser("proche.demonstration", OUVERT_A.plus(Duration.ofSeconds(9))))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("interdite");
        }
    }

    @Nested
    @DisplayName("États terminaux")
    class EtatsTerminaux {

        @Test
        @DisplayName("un appel clos ne se rejoint plus")
        void appelClos() {
            SessionAppel appel = ouvrir(SUIVI_PROGRAMME, true);
            appel.rejoindre(USAGER.toString(), OUVERT_A.plus(Duration.ofSeconds(10)));
            appel.terminer(OUVERT_A.plus(Duration.ofMinutes(10)));

            assertThatThrownBy(() -> appel.rejoindre("retardataire",
                    OUVERT_A.plus(Duration.ofMinutes(11))))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne se rejoint plus");
        }

        @Test
        @DisplayName("s'annule avant d'aboutir, jamais après")
        void annulation() {
            SessionAppel avant = ouvrir(SUIVI_PROGRAMME, true);
            avant.annuler(OUVERT_A.plus(Duration.ofSeconds(5)));
            assertThat(avant.etat()).isEqualTo(EtatAppel.ANNULE);

            SessionAppel engage = ouvrir(SUIVI_PROGRAMME, true);
            engage.rejoindre(USAGER.toString(), OUVERT_A.plus(Duration.ofSeconds(10)));
            assertThatThrownBy(() -> engage.annuler(OUVERT_A.plus(Duration.ofMinutes(1))))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("couvre la matrice des transitions, dans un sens comme dans l'autre")
        void matriceDesTransitions() {
            for (EtatAppel depart : EtatAppel.values()) {
                for (EtatAppel cible : EtatAppel.values()) {
                    depart.peutAllerVers(cible);
                }
                assertThat(depart.libelle()).isNotBlank();
            }
            assertThat(EtatAppel.OUVERT.estTerminal()).isFalse();
            assertThat(EtatAppel.EN_COURS.estTerminal()).isFalse();
            assertThat(EtatAppel.TERMINE.estTerminal()).isTrue();
            assertThat(EtatAppel.MANQUE.estTerminal()).isTrue();
            assertThat(EtatAppel.ANNULE.estTerminal()).isTrue();
            assertThat(EtatAppel.REFUSE.estTerminal()).isTrue();
            assertThat(EtatAppel.OUVERT.peutAllerVers(EtatAppel.REFUSE)).isTrue();
            assertThat(EtatAppel.EN_COURS.peutAllerVers(EtatAppel.REFUSE)).isFalse();
            assertThat(EtatAppel.REFUSE.peutAllerVers(EtatAppel.TERMINE)).isFalse();
        }

        @Test
        @DisplayName("se reconstitue depuis la persistance dans son état exact")
        void reconstitution() {
            Instant demarre = OUVERT_A.plus(Duration.ofSeconds(30));
            Instant termine = demarre.plus(Duration.ofMinutes(8));

            SessionAppel appel = SessionAppel.reconstituer(UUID.randomUUID(), USAGER, SQ_CN,
                    DEMANDE_DE_LUSAGER, false, USAGER.toString(), OUVERT_A, null,
                    new SessionAppel.EtatPersisteAppel(EtatAppel.TERMINE,
                            Set.of(USAGER.toString(), "inf.tremblay"), demarre, termine));

            assertThat(appel.etat()).isEqualTo(EtatAppel.TERMINE);
            assertThat(appel.duree()).contains(Duration.ofMinutes(8));
            assertThat(appel.participants()).hasSize(2);
        }

        @Test
        @DisplayName("se reconstitue même sans participant enregistré")
        void reconstitutionSansParticipant() {
            SessionAppel appel = SessionAppel.reconstituer(UUID.randomUUID(), USAGER, SQ_CN,
                    SUIVI_PROGRAMME, true, "inf.tremblay", OUVERT_A, null,
                    new SessionAppel.EtatPersisteAppel(EtatAppel.MANQUE, null, null, OUVERT_A));

            assertThat(appel.participants()).isEmpty();
            assertThat(appel.duree()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Garanties structurelles")
    class Garanties {

        @Test
        @DisplayName("aucun appel n'est jamais enregistré — constante, non réglage")
        void aucunEnregistrement() {
            assertThat(ouvrir(SUIVI_PROGRAMME, true).politiqueEnregistrement())
                    .isEqualTo(PolitiqueEnregistrement.JAMAIS);

            assertThat(PolitiqueEnregistrement.values())
                    .as("une seconde valeur ferait de l'absence d'enregistrement un réglage, "
                            + "et un réglage se change")
                    .hasSize(1);
        }

        @Test
        @DisplayName("réserve à l'équipe une nature dont l'attribut le dit, et l'ouvre à l'usager sinon")
        void naturesReservees() {
            assertThat(SessionAppel.estReserveeALEquipe(nature("SUIVI_PROGRAMME",
                    Map.of(SessionAppel.ATTRIBUT_RESERVEE_A_L_EQUIPE, "true")))).isTrue();
            assertThat(SessionAppel.estReserveeALEquipe(nature("DEMANDE_DE_LUSAGER",
                    Map.of(SessionAppel.ATTRIBUT_RESERVEE_A_L_EQUIPE, "false"))))
                    .as("interdire à l'usager d'appeler ferait de la plateforme un canal à sens "
                            + "unique, contraire à l'esprit de la section 10.4")
                    .isFalse();
        }

        @Test
        @DisplayName("décide par l'attribut, non par le code : une nature créée par l'établissement suit son attribut")
        void naturesDeLEtablissement() {
            assertThat(SessionAppel.estReserveeALEquipe(nature("RAPPEL_DU_PROCHE",
                    Map.of(SessionAppel.ATTRIBUT_RESERVEE_A_L_EQUIPE, "false")))).isFalse();
            assertThat(SessionAppel.estReserveeALEquipe(nature("DEMANDE_DE_LUSAGER",
                    Map.of(SessionAppel.ATTRIBUT_RESERVEE_A_L_EQUIPE, "true"))))
                    .as("le code « DEMANDE_DE_LUSAGER » ne décide de rien").isTrue();
        }

        @Test
        @DisplayName("tient pour réservée une nature qui ne porte pas l'attribut : l'oubli ne s'ouvre pas à l'usager")
        void sansAttributReservee() {
            assertThat(SessionAppel.estReserveeALEquipe(nature("SANS_ATTRIBUT", Map.of()))).isTrue();
        }
    }

    @Nested
    @DisplayName("Jeton d'accès média")
    class Jetons {

        @Test
        @DisplayName("refuse un jeton sans salle, sans expiration ou sans serveur")
        void champsObligatoires() {
            Instant expire = OUVERT_A.plus(Duration.ofMinutes(5));

            assertThatThrownBy(() -> new JetonAccesMedia(" ", "salle", expire, "wss://x", true))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JetonAccesMedia("jwt", " ", expire, "wss://x", true))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new JetonAccesMedia("jwt", "salle", null, "wss://x", true))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("jeton permanent");
            assertThatThrownBy(() -> new JetonAccesMedia("jwt", "salle", expire, " ", true))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("cesse d'être valide à son expiration")
        void validite() {
            Instant expire = OUVERT_A.plus(Duration.ofMinutes(5));
            JetonAccesMedia jeton = new JetonAccesMedia("jwt", "salle", expire, "wss://x", true);

            assertThat(jeton.estValideA(OUVERT_A)).isTrue();
            assertThat(jeton.estValideA(expire)).isFalse();
            assertThat(jeton.estValideA(expire.plusSeconds(1))).isFalse();
        }
    }

    @Nested
    @DisplayName("Appel qui sonne dans le vide")
    class SansReponse {

        private static final Instant APRES_LE_DELAI =
                OUVERT_A.plus(SessionAppel.DELAI_DE_REPONSE).plusSeconds(1);

        @Test
        @DisplayName("reste rejoignable tant que le délai de réponse court")
        void rejoignablePendantLeDelai() {
            SessionAppel session = ouvrir(SUIVI_PROGRAMME, true);

            assertThat(session.estRejoignableA(OUVERT_A)).isTrue();
            assertThat(session.estRejoignableA(
                    OUVERT_A.plus(SessionAppel.DELAI_DE_REPONSE).minusSeconds(1))).isTrue();
        }

        @Test
        @DisplayName("cesse d'être rejoignable passé le délai")
        void plusRejoignableApresLeDelai() {
            SessionAppel session = ouvrir(SUIVI_PROGRAMME, true);

            // Sans cette borne, l'écran de l'usager finit par proposer de rejoindre une salle
            // ouverte une heure plus tôt, que l'appelant a quittée depuis longtemps — et l'usager
            // y répond pendant que le véritable appel sonne ailleurs.
            assertThat(session.estRejoignableA(APRES_LE_DELAI)).isFalse();
            assertThat(session.aSonneDansLeVide(APRES_LE_DELAI)).isTrue();
        }

        @Test
        @DisplayName("un appel en cours reste rejoignable, quelle que soit son ancienneté")
        void enCoursTouJoursRejoignable() {
            SessionAppel session = ouvrir(SUIVI_PROGRAMME, true);
            session.rejoindre(USAGER.toString(), OUVERT_A.plusSeconds(30));

            // Une conversation qui dure n'est pas une sonnerie sans réponse : la couper au bout de
            // deux minutes raccrocherait au nez des participants.
            assertThat(session.estRejoignableA(APRES_LE_DELAI.plusSeconds(3600))).isTrue();
            assertThat(session.aSonneDansLeVide(APRES_LE_DELAI)).isFalse();
        }

        @Test
        @DisplayName("un appel clos n'est ni rejoignable ni à clore")
        void appelClos() {
            SessionAppel session = ouvrir(SUIVI_PROGRAMME, true);
            session.marquerManque(APRES_LE_DELAI);

            assertThat(session.estRejoignableA(APRES_LE_DELAI)).isFalse();
            assertThat(session.aSonneDansLeVide(APRES_LE_DELAI.plusSeconds(60))).isFalse();
        }

        @Test
        @DisplayName("un appel annulé ne se propose plus")
        void appelAnnule() {
            SessionAppel session = ouvrir(DEMANDE_DE_LUSAGER, false);
            session.annuler(OUVERT_A.plusSeconds(10));

            assertThat(session.estRejoignableA(OUVERT_A.plusSeconds(20))).isFalse();
            assertThat(session.aSonneDansLeVide(APRES_LE_DELAI)).isFalse();
        }
    }
}
