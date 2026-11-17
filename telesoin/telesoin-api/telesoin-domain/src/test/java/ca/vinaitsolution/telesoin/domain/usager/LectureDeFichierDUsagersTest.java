package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Lecture d'un fichier d'usagers.
 *
 * <p>Un import de cohorte se fait une fois, au démarrage d'un service, à partir d'un fichier qu'une
 * personne a exporté de son tableur. Tout ce qui peut mal tourner y tourne mal : le séparateur n'est
 * pas celui qu'on croit, les colonnes ne sont pas dans l'ordre, les dates sont écrites à la
 * française, l'encodage vient de Windows, et trois lignes sur deux cents sont fautives.
 *
 * <p>Le point de conception que ces cas fixent : <strong>refuser le fichier entier pour une ligne
 * fautive</strong> renvoie l'utilisateur à son tableur, où il corrigera mal ; et <strong>importer en
 * silence</strong> lui fait croire à une cohorte complète. La bonne réponse est d'importer ce qui
 * est lisible et de nommer précisément ce qui ne l'est pas.
 */
@DisplayName("Lecture d'un fichier d'usagers")
class LectureDeFichierDUsagersTest {

    private static final String NAM_VALIDE = "TREL48031212";
    private static final String AUTRE_NAM = "GAGR52110518";

    @Nested
    @DisplayName("Formats rencontrés en pratique")
    class Formats {

        @Test
        @DisplayName("lit un fichier séparé par des points-virgules — export francophone")
        void pointVirgule() {
            LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire("""
                    nam;nom;prenom;dateDeNaissance;telephone
                    %s;Tremblay;Louise;1948-03-12;418-555-0148
                    """.formatted(NAM_VALIDE));

            assertThat(compte.separateur()).isEqualTo(";");
            assertThat(compte.identitesLisibles()).singleElement().satisfies(identite -> {
                assertThat(identite.nom()).isEqualTo("Tremblay");
                assertThat(identite.prenom()).isEqualTo("Louise");
                assertThat(identite.dateDeNaissance()).isEqualTo(LocalDate.of(1948, 3, 12));
                assertThat(identite.telephone()).isEqualTo("418-555-0148");
            });
        }

        @Test
        @DisplayName("lit un fichier séparé par des virgules — export anglophone")
        void virgule() {
            LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire("""
                    nam,nom,prenom,dateDeNaissance
                    %s,Tremblay,Louise,1948-03-12
                    """.formatted(NAM_VALIDE));

            assertThat(compte.separateur()).isEqualTo(",");
            assertThat(compte.identitesLisibles()).hasSize(1);
        }

        @Test
        @DisplayName("lit un fichier séparé par des tabulations — extrait de système hospitalier")
        void tabulation() {
            LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire(
                    "nam\tnom\tprenom\tdateDeNaissance\n"
                            + NAM_VALIDE + "\tTremblay\tLouise\t1948-03-12\n");

            assertThat(compte.identitesLisibles()).hasSize(1);
        }

        @Test
        @DisplayName("reconnaît les colonnes par leur sens, quel que soit leur ordre")
        void colonnesDansLeDesordre() {
            LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire("""
                    Prénom;Nom de famille;Date de naissance;No assurance maladie
                    Louise;Tremblay;1948-03-12;%s
                    """.formatted(NAM_VALIDE));

            // L'ordre des colonnes varie d'un service à l'autre : exiger un ordre précis garantit
            // qu'on renvoie l'utilisateur reformater son fichier.
            assertThat(compte.identitesLisibles()).singleElement().satisfies(identite -> {
                assertThat(identite.nom()).isEqualTo("Tremblay");
                assertThat(identite.prenom()).isEqualTo("Louise");
            });
        }

        @Test
        @DisplayName("accepte une date écrite à la française")
        void dateFrancaise() {
            LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire("""
                    nam;nom;prenom;ddn
                    %s;Tremblay;Louise;12/03/1948
                    """.formatted(NAM_VALIDE));

            assertThat(compte.identitesLisibles()).singleElement()
                    .satisfies(identite ->
                            assertThat(identite.dateDeNaissance()).isEqualTo(LocalDate.of(1948, 3, 12)));
        }

        @Test
        @DisplayName("supporte la marque d'ordre des octets d'un export Windows")
        void marqueDOrdre() {
            LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire(
                    "﻿nam;nom;prenom;dateDeNaissance\n"
                            + NAM_VALIDE + ";Tremblay;Louise;1948-03-12\n");

            // Sans cela, la première colonne s'appelle « ﻿nam » et n'est jamais reconnue : le
            // fichier est refusé en bloc pour un caractère invisible.
            assertThat(compte.identitesLisibles()).hasSize(1);
        }

        @Test
        @DisplayName("respecte les champs encadrés de guillemets")
        void champsEncadres() {
            LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire("""
                    nam;nom;prenom;dateDeNaissance
                    %s;"Tremblay-Côté";"Marie, Louise";1948-03-12
                    """.formatted(NAM_VALIDE));

            assertThat(compte.identitesLisibles()).singleElement().satisfies(identite -> {
                assertThat(identite.nom()).isEqualTo("Tremblay-Côté");
                assertThat(identite.prenom()).isEqualTo("Marie, Louise");
            });
        }
    }

    @Nested
    @DisplayName("Ce qui est refusé, et comment")
    class Refus {

        @Test
        @DisplayName("refuse une ligne sans faire échouer les autres")
        void unePleineLigneFautive() {
            LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire("""
                    nam;nom;prenom;dateDeNaissance
                    %s;Tremblay;Louise;1948-03-12
                    NAM-INVALIDE;Gagnon;Robert;1952-11-05
                    %s;Gagnon;Robert;1952-11-05
                    """.formatted(NAM_VALIDE, AUTRE_NAM));

            // Sur deux cents lignes, une anomalie ne doit pas rejeter les cent quatre-vingt-dix-neuf
            // autres — mais elle doit être nommée.
            assertThat(compte.identitesLisibles()).hasSize(2);
            assertThat(compte.refusees()).singleElement().satisfies(ligne -> {
                assertThat(ligne.numeroLigne())
                        .as("le numéro annoncé est celui que l'utilisateur voit dans son tableur")
                        .isEqualTo(3);
                assertThat(ligne.refus()).contains("assurance maladie");
            });
        }

        @Test
        @DisplayName("nomme la date illisible plutôt que d'écarter la ligne sans raison")
        void dateIllisible() {
            LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire("""
                    nam;nom;prenom;dateDeNaissance
                    %s;Tremblay;Louise;le 12 mars 1948
                    """.formatted(NAM_VALIDE));

            assertThat(compte.refusees()).singleElement()
                    .satisfies(ligne -> assertThat(ligne.refus()).contains("AAAA-MM-JJ"));
        }

        @Test
        @DisplayName("refuse le fichier quand une colonne obligatoire manque")
        void colonneObligatoireAbsente() {
            // Ici le refus global est juste : sans colonne de numéro, aucune ligne n'est
            // exploitable, et importer « ce qu'on peut » créerait des fiches sans identité.
            assertThatThrownBy(() -> LectureDeFichierDUsagers.lire("""
                    nom;prenom;dateDeNaissance
                    Tremblay;Louise;1948-03-12
                    """))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("nam");
        }

        @Test
        @DisplayName("refuse un fichier vide")
        void fichierVide() {
            assertThatThrownBy(() -> LectureDeFichierDUsagers.lire("   "))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> LectureDeFichierDUsagers.lire(null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse un en-tête sans séparateur reconnaissable")
        void sansSeparateur() {
            assertThatThrownBy(() -> LectureDeFichierDUsagers.lire("nam nom prenom\nvaleurs"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("séparateur");
        }

        @Test
        @DisplayName("refuse un fichier trop volumineux pour être importé en séance")
        void fichierDemesure() {
            StringBuilder enorme = new StringBuilder("nam;nom;prenom;dateDeNaissance\n");
            for (int ligne = 0; ligne <= LectureDeFichierDUsagers.LIGNES_MAXIMUM; ligne++) {
                enorme.append(NAM_VALIDE).append(";Tremblay;Louise;1948-03-12\n");
            }

            // Au-delà, ce n'est plus un import mais une migration : elle se prépare avec l'équipe
            // technique plutôt qu'en pleine journée de travail.
            assertThatThrownBy(() -> LectureDeFichierDUsagers.lire(enorme.toString()))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("prépare");
        }

        @Test
        @DisplayName("ignore les lignes vides intercalées")
        void lignesVides() {
            LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire("""
                    nam;nom;prenom;dateDeNaissance

                    %s;Tremblay;Louise;1948-03-12

                    """.formatted(NAM_VALIDE));

            // Un tableur laisse volontiers des lignes vides en fin de fichier : les compter comme
            // des refus ferait paraître l'import fautif alors qu'il est complet.
            assertThat(compte.identitesLisibles()).hasSize(1);
            assertThat(compte.refusees()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Cas limites du découpage et du refus")
    class CasLimites {

        @Test
        @DisplayName("un fichier absent, vide ou fait de lignes blanches est refusé")
        void fichierSansContenu() {
            assertThatThrownBy(() -> LectureDeFichierDUsagers.lire(null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("vide");
            assertThatThrownBy(() -> LectureDeFichierDUsagers.lire("   "))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> LectureDeFichierDUsagers.lire("\n\n   \n"))
                    .as("un fichier de lignes blanches ne contient aucune ligne exploitable")
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un guillemet doublé à l'intérieur d'un champ encadré vaut un guillemet")
        void guillemetDouble() {
            /*
             * C'est la convention des tableurs. Sans elle, un nom comme « Jean "Le grand" » ouvrirait
             * un champ encadré qui ne se referme jamais, et tout le reste de la ligne — date,
             * téléphone — glisserait dans la colonne du nom sans qu'aucun refus ne soit émis.
             */
            // Ligne écrite par concaténation : trois guillemets consécutifs fermeraient un bloc
            // de texte Java avant la fin de la ligne CSV qu'on veut justement décrire.
            String fichier = "nam;nom;prenom;dateDeNaissance\n"
                    + NAM_VALIDE + ";\"Tremblay \"\"dit Latour\"\"\";Louise;1948-03-12\n";

            LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire(fichier);

            assertThat(compte.identitesLisibles()).singleElement().satisfies(identite ->
                    assertThat(identite.nom()).isEqualTo("Tremblay \"dit Latour\""));
        }

        @Test
        @DisplayName("un séparateur à l'intérieur d'un champ encadré ne découpe pas")
        void separateurEncadre() {
            LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire("""
                    nam;nom;prenom;dateDeNaissance
                    %s;"Tremblay;Latour";Louise;1948-03-12
                    """.formatted(NAM_VALIDE));

            assertThat(compte.identitesLisibles()).singleElement().satisfies(identite ->
                    assertThat(identite.nom()).isEqualTo("Tremblay;Latour"));
        }

        @Test
        @DisplayName("une ligne plus courte que l'en-tête laisse les colonnes manquantes vides")
        void ligneTropCourte() {
            // Les colonnes facultatives manquent souvent en fin de ligne ; refuser la ligne entière
            // pour un téléphone absent priverait l'import de l'usager lui-même.
            LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire("""
                    nam;nom;prenom;dateDeNaissance;telephone;courriel
                    %s;Tremblay;Louise;1948-03-12
                    """.formatted(NAM_VALIDE));

            assertThat(compte.identitesLisibles()).singleElement().satisfies(identite -> {
                assertThat(identite.telephone()).isNull();
                assertThat(identite.courriel()).isNull();
            });
        }

        @Test
        @DisplayName("une date absente est refusée en le disant")
        void dateAbsente() {
            LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire("""
                    nam;nom;prenom;dateDeNaissance
                    %s;Tremblay;Louise;
                    """.formatted(NAM_VALIDE));

            assertThat(compte.refusees()).singleElement().satisfies(ligne ->
                    assertThat(ligne.refus()).contains("Date de naissance absente"));
        }

        @Test
        @DisplayName("une date au bon format mais impossible est refusée en la citant")
        void dateImpossible() {
            /*
             * « 32/13/1948 » passe l'expression régulière mais ne désigne aucun jour. Citer la
             * valeur permet à la personne de la retrouver dans son tableur ; un simple « ligne
             * refusée » l'obligerait à relire deux cents lignes.
             */
            LectureDeFichierDUsagers.Compte compte = LectureDeFichierDUsagers.lire("""
                    nam;nom;prenom;dateDeNaissance
                    %s;Tremblay;Louise;32/13/1948
                    """.formatted(NAM_VALIDE));

            assertThat(compte.refusees()).singleElement().satisfies(ligne ->
                    assertThat(ligne.refus()).contains("illisible").contains("32/13/1948"));
        }

        @Test
        @DisplayName("un compte sans ligne ni colonne reconnue vaut listes vides, non une erreur")
        void compteVide() {
            LectureDeFichierDUsagers.Compte vide =
                    new LectureDeFichierDUsagers.Compte(null, ";", null);

            assertThat(vide.lignes()).isEmpty();
            assertThat(vide.colonnesReconnues()).isEmpty();
            assertThat(vide.identitesLisibles()).isEmpty();
            assertThat(vide.refusees()).isEmpty();
        }

        @Test
        @DisplayName("une anomalie imprévue refuse sa ligne, jamais l'import entier")
        void filetDeSecurite() {
            /*
             * Le rang de colonne est ici volontairement absurde — ce qu'aucun en-tête ne produit,
             * et ce qu'une évolution du code d'appel pourrait produire demain. Ce qui compte n'est
             * pas le cas lui-même mais la propriété : sur deux cents lignes, une anomalie que le
             * domaine n'a pas prévue nommément doit refuser *sa* ligne, en le disant, et laisser
             * passer les cent quatre-vingt-dix-neuf autres.
             */
            LectureDeFichierDUsagers.LigneLue ligne = LectureDeFichierDUsagers.lireUneLigne(
                    7, List.of(NAM_VALIDE, "Tremblay", "Louise", "1948-03-12"),
                    Map.of("nam", -1));

            assertThat(ligne.estLisible()).isFalse();
            assertThat(ligne.numeroLigne())
                    .as("le numéro reste celui du fichier : c'est par lui qu'on retrouve la ligne")
                    .isEqualTo(7);
            assertThat(ligne.refus()).isEqualTo("Ligne illisible.");
        }
    }
}
