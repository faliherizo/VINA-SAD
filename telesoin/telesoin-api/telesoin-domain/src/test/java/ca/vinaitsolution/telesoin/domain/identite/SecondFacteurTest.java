package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Second facteur — les règles, éprouvées sans rien calculer.
 *
 * <p>Le calcul du code est un port : le domaine ne sait pas produire un code, il sait décider si
 * l'on en accepte un. C'est ce qui rend ces règles vérifiables — tolérance d'horloge, usage unique,
 * verrouillage — là où un calcul incorporé aurait obligé à manipuler des secrets et des horloges
 * pour éprouver une condition d'égalité.
 */
class SecondFacteurTest {

    private static final String COMPTE = "inf.tremblay";
    private static final String SECRET = "JBSWY3DPEHPK3PXP";
    private static final Instant MAINTENANT = Instant.parse("2026-08-26T12:00:00Z");

    /** Calcul d'essai : le code est le numéro de pas, ce qui rend chaque tranche reconnaissable. */
    private static final CalculTotp CALCUL = (secret, pas) -> "C" + pas;

    /** Générateur d'essai : suite prévisible, pour que l'assertion porte sur la règle. */
    private static final class GenerateurCompte implements GenerateurDeSecret {
        private int rang;

        @Override
        public String secretTotp() {
            return SECRET;
        }

        @Override
        public String codeDeSecours() {
            return "SECOURS-" + rang++;
        }
    }

    /** Empreinte d'essai : préfixe reconnaissable, comparaison exacte. */
    private static final EmpreinteMotDePasse EMPREINTE = new EmpreinteMotDePasse() {
        @Override
        public String calculer(String enClair) {
            return "empreinte(" + enClair + ')';
        }

        @Override
        public boolean correspond(String enClair, String empreinte) {
            return calculer(enClair).equals(empreinte);
        }
    };

    private static String codeDe(Instant instant, long decalageDePas) {
        return "C" + (instant.getEpochSecond() / CalculTotp.SECONDES_PAR_PAS + decalageDePas);
    }

    private static SecondFacteur actif() {
        SecondFacteur facteur = SecondFacteur.amorcer(COMPTE, SECRET);
        facteur.confirmer(codeDe(MAINTENANT, 0), CALCUL, new GenerateurCompte(), EMPREINTE,
                MAINTENANT);
        return facteur;
    }

    @Nested
    @DisplayName("Amorce et confirmation")
    class Amorce {

        @Test
        void amorce_sans_rien_exiger_encore() {
            // Un secret remis ne protège rien : la personne peut encore se connecter comme avant.
            SecondFacteur facteur = SecondFacteur.amorcer(COMPTE, SECRET);

            assertThat(facteur.etat()).isEqualTo(SecondFacteur.Etat.EN_ATTENTE_DE_PREUVE);
            assertThat(facteur.estActif()).isFalse();
            assertThat(facteur.secret()).isEqualTo(SECRET);
            assertThat(facteur.identifiantCompte()).isEqualTo(COMPTE);
        }

        @Test
        void refuse_une_amorce_sans_compte_ni_secret() {
            // Les deux formes d'absence, pour chacun : « null » vient d'un appel, la chaîne vide
            // d'un formulaire. N'en éprouver qu'une laisse l'autre sans garde.
            assertThatThrownBy(() -> SecondFacteur.amorcer(" ", SECRET))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("compte");
            assertThatThrownBy(() -> SecondFacteur.amorcer(null, SECRET))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("compte");
            assertThatThrownBy(() -> SecondFacteur.amorcer(COMPTE, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne vérifie rien");
            assertThatThrownBy(() -> SecondFacteur.amorcer(COMPTE, "  "))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne vérifie rien");
        }

        @Test
        @DisplayName("n'active jamais sans preuve : c'est la faute qui enferme quelqu'un dehors")
        void refuse_de_confirmer_sur_un_code_faux() {
            SecondFacteur facteur = SecondFacteur.amorcer(COMPTE, SECRET);

            assertThatThrownBy(() -> facteur.confirmer("000000", CALCUL, new GenerateurCompte(),
                    EMPREINTE, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("l'heure de votre appareil");
            assertThat(facteur.estActif()).isFalse();
        }

        @Test
        void active_et_remet_les_codes_de_secours_une_seule_fois() {
            SecondFacteur facteur = SecondFacteur.amorcer(COMPTE, SECRET);

            List<String> secours = facteur.confirmer(codeDe(MAINTENANT, 0), CALCUL,
                    new GenerateurCompte(), EMPREINTE, MAINTENANT);

            assertThat(facteur.estActif()).isTrue();
            assertThat(secours).hasSize(SecondFacteur.CODES_DE_SECOURS);
            assertThat(facteur.codesDeSecoursRestants()).isEqualTo(SecondFacteur.CODES_DE_SECOURS);
            // Les codes sont empreints en base : les lire tels quels vaudrait le second facteur.
            assertThat(facteur.etatPersiste().empreintesDeSecours())
                    .allSatisfy(trace -> assertThat(trace).startsWith("empreinte("));
        }

        @Test
        void refuse_une_seconde_confirmation() {
            SecondFacteur facteur = actif();

            assertThatThrownBy(() -> facteur.confirmer(codeDe(MAINTENANT, 0), CALCUL,
                    new GenerateurCompte(), EMPREINTE, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà actif");
        }
    }

    @Nested
    @DisplayName("Vérification à la connexion")
    class Verification {

        @Test
        void accepte_le_code_de_la_tranche_courante() {
            SecondFacteur facteur = actif();
            Instant plusTard = MAINTENANT.plusSeconds(60);

            assertThat(facteur.verifier(codeDe(plusTard, 0), CALCUL, plusTard)).isTrue();
        }

        @Test
        @DisplayName("tolère une dérive d'horloge d'un pas, pas davantage")
        void tolere_un_pas_de_derive() {
            SecondFacteur facteur = actif();
            Instant plusTard = MAINTENANT.plusSeconds(300);

            assertThat(facteur.verifier(codeDe(plusTard, 1), CALCUL, plusTard)).isTrue();

            SecondFacteur autre = actif();
            assertThat(autre.verifier(codeDe(plusTard, -1), CALCUL, plusTard)).isTrue();

            // Deux pas : refusé. Élargir la fenêtre multiplie les codes acceptés au même instant.
            SecondFacteur troisieme = actif();
            assertThat(troisieme.verifier(codeDe(plusTard, 2), CALCUL, plusTard)).isFalse();
        }

        @Test
        @DisplayName("un code ne sert qu'une fois, même dans sa propre tranche")
        void refuse_le_rejeu() {
            /*
             * Sans cette règle, un code lu par-dessus l'épaule ou resté dans un journal de relais
             * reste valable jusqu'à la fin de sa tranche — c'est-à-dire exactement le temps dont
             * dispose celui qui l'a lu.
             */
            SecondFacteur facteur = actif();
            Instant plusTard = MAINTENANT.plusSeconds(300);
            String code = codeDe(plusTard, 0);

            assertThat(facteur.verifier(code, CALCUL, plusTard)).isTrue();
            assertThat(facteur.verifier(code, CALCUL, plusTard)).isFalse();
        }

        @Test
        void refuse_un_code_anterieur_a_celui_deja_accepte() {
            // Le pas retenu ferme aussi les tranches précédentes : sans cela, la tolérance de
            // dérive rouvrirait un code que l'on vient de consommer.
            SecondFacteur facteur = actif();
            Instant plusTard = MAINTENANT.plusSeconds(300);
            facteur.verifier(codeDe(plusTard, 0), CALCUL, plusTard);

            assertThat(facteur.verifier(codeDe(plusTard, -1), CALCUL, plusTard)).isFalse();
        }

        @Test
        void refuse_un_code_vide_ou_absent() {
            SecondFacteur facteur = actif();

            assertThat(facteur.verifier(null, CALCUL, MAINTENANT.plusSeconds(300))).isFalse();
            assertThat(facteur.verifier("   ", CALCUL, MAINTENANT.plusSeconds(300))).isFalse();
        }

        @Test
        void ignore_les_espaces_et_tirets_recopies_a_la_main() {
            // Les codes se lisent sur un téléphone et se retapent : la ponctuation n'est pas une
            // erreur de saisie.
            SecondFacteur facteur = actif();
            Instant plusTard = MAINTENANT.plusSeconds(300);

            assertThat(facteur.verifier(" " + codeDe(plusTard, 0) + " ", CALCUL, plusTard)).isTrue();
        }

        @Test
        void refuse_de_verifier_un_facteur_non_actif() {
            SecondFacteur facteur = SecondFacteur.amorcer(COMPTE, SECRET);

            assertThatThrownBy(() -> facteur.verifier("C1", CALCUL, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("n'est pas actif");
        }

        @Test
        @DisplayName("verrouille après cinq échecs : six chiffres se devinent sinon")
        void verrouille_apres_cinq_echecs() {
            SecondFacteur facteur = actif();
            Instant plusTard = MAINTENANT.plusSeconds(300);

            for (int essai = 0; essai < SecondFacteur.ECHECS_AVANT_VERROUILLAGE; essai++) {
                assertThat(facteur.verifier("000000", CALCUL, plusTard)).isFalse();
            }

            assertThat(facteur.estVerrouilleA(plusTard)).isTrue();
            assertThatThrownBy(() -> facteur.verifier(codeDe(plusTard, 0), CALCUL, plusTard))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Trop de codes");
        }

        @Test
        void le_verrou_se_leve_de_lui_meme() {
            SecondFacteur facteur = actif();
            Instant plusTard = MAINTENANT.plusSeconds(300);
            for (int essai = 0; essai < SecondFacteur.ECHECS_AVANT_VERROUILLAGE; essai++) {
                facteur.verifier("000000", CALCUL, plusTard);
            }

            Instant apres = plusTard.plus(SecondFacteur.DUREE_DE_VERROUILLAGE).plusSeconds(1);

            assertThat(facteur.estVerrouilleA(apres)).isFalse();
            assertThat(facteur.verifier(codeDe(apres, 0), CALCUL, apres)).isTrue();
        }

        @Test
        void un_code_juste_efface_les_echecs_accumules() {
            // Sinon quatre fautes de frappe étalées sur la semaine verrouilleraient au cinquième
            // jour, sans que rien ne l'explique.
            SecondFacteur facteur = actif();
            Instant plusTard = MAINTENANT.plusSeconds(300);
            facteur.verifier("000000", CALCUL, plusTard);
            facteur.verifier(codeDe(plusTard, 0), CALCUL, plusTard);

            Instant encorePlusTard = plusTard.plusSeconds(300);
            for (int essai = 0; essai < SecondFacteur.ECHECS_AVANT_VERROUILLAGE - 1; essai++) {
                facteur.verifier("000000", CALCUL, encorePlusTard);
            }

            assertThat(facteur.estVerrouilleA(encorePlusTard)).isFalse();
        }
    }

    @Nested
    @DisplayName("Codes de secours")
    class Secours {

        @Test
        void un_code_de_secours_ouvre_et_se_consomme() {
            SecondFacteur facteur = SecondFacteur.amorcer(COMPTE, SECRET);
            List<String> secours = new ArrayList<>(facteur.confirmer(codeDe(MAINTENANT, 0), CALCUL,
                    new GenerateurCompte(), EMPREINTE, MAINTENANT));

            assertThat(facteur.consommerUnCodeDeSecours(secours.getFirst(), EMPREINTE, MAINTENANT))
                    .isTrue();
            assertThat(facteur.codesDeSecoursRestants())
                    .isEqualTo(SecondFacteur.CODES_DE_SECOURS - 1);
            // Usage unique : le même code ne rouvre pas.
            assertThat(facteur.consommerUnCodeDeSecours(secours.getFirst(), EMPREINTE, MAINTENANT))
                    .isFalse();
        }

        @Test
        void un_code_de_secours_inconnu_compte_comme_un_echec() {
            SecondFacteur facteur = actif();

            for (int essai = 0; essai < SecondFacteur.ECHECS_AVANT_VERROUILLAGE; essai++) {
                assertThat(facteur.consommerUnCodeDeSecours("INCONNU", EMPREINTE, MAINTENANT))
                        .isFalse();
            }

            assertThat(facteur.estVerrouilleA(MAINTENANT)).isTrue();
            assertThatThrownBy(
                    () -> facteur.consommerUnCodeDeSecours("INCONNU", EMPREINTE, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Trop de codes");
        }

        @Test
        void renouveler_annule_les_codes_precedents() {
            // C'est le geste qu'on fait quand on croit une liste compromise : les anciens doivent
            // cesser de valoir à l'instant même.
            /*
             * Un seul générateur pour les deux séries.
             *
             * En construire un second le faisait repartir de zéro : la « nouvelle » série
             * reproduisait la première à l'identique, et l'essai concluait que le renouvellement
             * n'annulait rien. Un double qui rend deux fois la même valeur fait dire à l'essai le
             * contraire de ce qu'il vérifie.
             */
            GenerateurCompte generateur = new GenerateurCompte();
            SecondFacteur facteur = SecondFacteur.amorcer(COMPTE, SECRET);
            List<String> premiers = new ArrayList<>(facteur.confirmer(codeDe(MAINTENANT, 0), CALCUL,
                    generateur, EMPREINTE, MAINTENANT));

            List<String> seconds = facteur.renouvelerLesCodesDeSecours(generateur, EMPREINTE);

            assertThat(seconds).doesNotContainAnyElementsOf(premiers);

            assertThat(seconds).hasSize(SecondFacteur.CODES_DE_SECOURS);
            assertThat(facteur.codesDeSecoursRestants()).isEqualTo(SecondFacteur.CODES_DE_SECOURS);
            assertThat(facteur.consommerUnCodeDeSecours(premiers.getFirst(), EMPREINTE, MAINTENANT))
                    .isFalse();
        }

        @Test
        void refuse_de_consommer_ou_de_renouveler_sur_un_facteur_non_actif() {
            SecondFacteur facteur = SecondFacteur.amorcer(COMPTE, SECRET);

            assertThatThrownBy(() -> facteur.consommerUnCodeDeSecours("X", EMPREINTE, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(
                    () -> facteur.renouvelerLesCodesDeSecours(new GenerateurCompte(), EMPREINTE))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Persistance")
    class Persistance {

        @Test
        void se_reconstitue_tel_qu_il_a_ete_laisse() {
            SecondFacteur facteur = actif();
            Instant plusTard = MAINTENANT.plusSeconds(300);
            facteur.verifier(codeDe(plusTard, 0), CALCUL, plusTard);

            SecondFacteur relu = SecondFacteur.reconstituer(COMPTE, SECRET,
                    facteur.etatPersiste());

            assertThat(relu.estActif()).isTrue();
            assertThat(relu.codesDeSecoursRestants()).isEqualTo(SecondFacteur.CODES_DE_SECOURS);
            // Le pas retenu survit au redémarrage : sans cela, un code consommé redeviendrait
            // valable au prochain déploiement, ce qui est précisément le pire moment.
            assertThat(relu.verifier(codeDe(plusTard, 0), CALCUL, plusTard)).isFalse();
        }

        @Test
        void se_reconstitue_meme_sans_code_de_secours_enregistre() {
            SecondFacteur relu = SecondFacteur.reconstituer(COMPTE, SECRET,
                    new SecondFacteur.EtatPersiste(SecondFacteur.Etat.ACTIF, null, null, 0, null));

            assertThat(relu.codesDeSecoursRestants()).isZero();
            assertThat(relu.estVerrouilleA(MAINTENANT)).isFalse();
        }

        @Test
        void rend_un_etat_que_l_appelant_ne_peut_pas_modifier() {
            SecondFacteur facteur = actif();

            assertThatThrownBy(() -> facteur.etatPersiste().empreintesDeSecours().clear())
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void reporte_le_verrou_dans_l_etat_persiste() {
            SecondFacteur facteur = actif();
            for (int essai = 0; essai < SecondFacteur.ECHECS_AVANT_VERROUILLAGE; essai++) {
                facteur.verifier("000000", CALCUL, MAINTENANT);
            }

            assertThat(facteur.etatPersiste().verrouilleJusqua())
                    .isEqualTo(MAINTENANT.plus(Duration.ofMinutes(15)));
        }
    }
}
