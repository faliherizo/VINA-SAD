package ca.vinaitsolution.telesoin.domain.profil;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.SaisieDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Profil d'utilisateur.
 *
 * <p>Le profil est la seule donnée que son titulaire se donne à lui-même et que les autres lisent.
 * Deux garde-fous en découlent, et ces tests les fixent : le nom affiché ne doit pas permettre
 * d'imiter une mention du système, et la photo doit pouvoir être reprise à tout moment.
 */
@DisplayName("Profil d'utilisateur")
class ProfilUtilisateurTest {

    private static final IdentifiantEtablissement ETABLISSEMENT =
            new IdentifiantEtablissement("SQ-CN");
    private static final Instant MAINTENANT = Instant.parse("2026-08-18T12:00:00Z");

    /** Le référentiel des métiers tel que la configuration le déclare, réduit à l'essentiel. */
    private static final TypeDeReferentiel TYPE = TypeDeReferentiel
            .declarer(ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION, "identite")
            .attribut(ChampDeConfiguration.booleen(ProfilUtilisateur.ATTRIBUT_SOIGNANTE, false))
            .attribut(ChampDeConfiguration.booleen(ProfilUtilisateur.ATTRIBUT_GENERIQUE, false))
            .valeurs(SemenceDeValeur.de("INFIRMIERE", "Infirmière ou infirmier")
                            .avec(ProfilUtilisateur.ATTRIBUT_SOIGNANTE, "true"),
                    SemenceDeValeur.de("MEDECIN", "Médecin").avec(ProfilUtilisateur.ATTRIBUT_SOIGNANTE, "true"),
                    SemenceDeValeur.de("AUTRE", "Autre").avec(ProfilUtilisateur.ATTRIBUT_GENERIQUE, "true"));

    private final AtomicLong compteur = new AtomicLong();
    private Referentiel professions = Referentiel.semer(TYPE, ETABLISSEMENT,
            () -> new UUID(0xB, compteur.incrementAndGet()), Optional.empty());

    private IdentifiantValeur metier(String code) {
        return professions.parCode(code).orElseThrow().id();
    }

    /** Ajoute une valeur comme le ferait l'administration de l'établissement. */
    private IdentifiantValeur ajouter(String code, String libelle, Map<String, String> attributs) {
        IdentifiantValeur id = new IdentifiantValeur(new UUID(0xC, compteur.incrementAndGet()));
        professions = professions.ajouter(id, new SaisieDeValeur(code, Libelles.francais(libelle), attributs,
                null, null), Optional.empty());
        return id;
    }

    private ProfilUtilisateur profil() {
        return ProfilUtilisateur.parDefaut("inf.tremblay", ETABLISSEMENT);
    }

    @Test
    @DisplayName("part de l'identifiant tant que rien n'est renseigné")
    void profilParDefaut() {
        ProfilUtilisateur profil = profil();

        // Inventer un nom à partir de l'identifiant produirait des « Inf Tremblay » là où la
        // personne s'appelle autrement — et un usager qui appelle se fie à ce nom.
        assertThat(profil.nomAffichage()).isEqualTo("inf.tremblay");
        assertThat(profil.photo()).isEmpty();
        // Rien n'est déclaré : le profil montre la valeur générique de l'établissement, sans la
        // retenir — renommée par l'administration, elle se relit sous son nouveau nom.
        assertThat(profil.profession()).isEmpty();
        assertThat(profil.professionMontree(professions)).map(valeur -> valeur.id()).contains(metier("AUTRE"));
        assertThat(profil.libelleProfession(professions)).contains("Autre");
    }

    @Nested
    @DisplayName("Ce que décident les attributs du référentiel des métiers (ADR-0004)")
    class AttributsDuMetier {

        @Test
        @DisplayName("une valeur générique créée par l'établissement est remplacée par la précision")
        void generiqueCreeeParLEtablissement() {
            IdentifiantValeur nonPrecise = ajouter("NON_PRECISE", "Non précisé",
                    Map.of(ProfilUtilisateur.ATTRIBUT_GENERIQUE, "true"));
            ProfilUtilisateur profil = profil();

            profil.decrire("Camille Roy", nonPrecise, "Agente de planification", MAINTENANT);

            assertThat(profil.libelleProfession(professions)).contains("Agente de planification");
        }

        @Test
        @DisplayName("une valeur nouvelle, non générique, garde son libellé devant la précision")
        void specifiqueCreeeParLEtablissement() {
            IdentifiantValeur ergo = ajouter("ERGOTHERAPEUTE", "Ergothérapeute",
                    Map.of(ProfilUtilisateur.ATTRIBUT_SOIGNANTE, "true"));
            ProfilUtilisateur profil = profil();

            profil.decrire("Camille Roy", ergo, "réadaptation", MAINTENANT);

            assertThat(profil.libelleProfession(professions)).contains("Ergothérapeute — réadaptation");
            assertThat(professions.valeur(ergo).attributVrai(ProfilUtilisateur.ATTRIBUT_SOIGNANTE)).isTrue();
        }

        @Test
        @DisplayName("sans précision, le libellé de la valeur seul")
        void sansPrecision() {
            ProfilUtilisateur profil = profil();

            profil.decrire("Julie Tremblay", metier("INFIRMIERE"), null, MAINTENANT);

            assertThat(profil.libelleProfession(professions)).contains("Infirmière ou infirmier");
        }

        @Test
        @DisplayName("la valeur générique montrée par défaut est la première active, dans l'ordre de l'établissement")
        void generiqueParDefaut() {
            IdentifiantValeur nonPrecise = ajouter("NON_PRECISE", "Non précisé",
                    Map.of(ProfilUtilisateur.ATTRIBUT_GENERIQUE, "true"));
            professions = professions.desactiver(metier("AUTRE"));

            assertThat(ProfilUtilisateur.professionGenerique(professions)).map(valeur -> valeur.id())
                    .contains(nonPrecise);
        }

        @Test
        @DisplayName("sans valeur générique active, un profil vierge ne se voit prêter aucun métier")
        void aucuneGenerique() {
            professions = professions.desactiver(metier("AUTRE"));
            ProfilUtilisateur vierge = profil();
            ProfilUtilisateur recharge = ProfilUtilisateur.reconstituer("inf.roy", ETABLISSEMENT, "Camille Roy",
                    null, "Agente de planification", null, MAINTENANT);

            assertThat(vierge.professionMontree(professions)).isEmpty();
            assertThat(vierge.libelleProfession(professions)).isEmpty();
            // La précision reste ce que la personne a dit d'elle : on la montre seule.
            assertThat(recharge.libelleProfession(professions)).contains("Agente de planification");
        }

        @Test
        @DisplayName("une valeur déclarée puis désactivée reste montrée : c'est ce que la personne a dit")
        void declareePuisDesactivee() {
            ProfilUtilisateur profil = profil();
            profil.decrire("Julie Tremblay", metier("INFIRMIERE"), "soins à domicile", MAINTENANT);

            professions = professions.desactiver(metier("INFIRMIERE"));

            assertThat(profil.libelleProfession(professions)).contains("Infirmière ou infirmier — soins à domicile");
        }

        @Test
        @DisplayName("une valeur inconnue du référentiel est signalée, non inventée")
        void valeurInconnue() {
            ProfilUtilisateur profil = profil();
            profil.decrire("Julie Tremblay", new IdentifiantValeur(UUID.randomUUID()), null, MAINTENANT);

            assertThatThrownBy(() -> profil.libelleProfession(professions))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Test
    @DisplayName("retient le nom, le métier et la précision")
    void decrire() {
        ProfilUtilisateur profil = profil();

        profil.decrire("Julie Tremblay", metier("INFIRMIERE"), "soins à domicile", MAINTENANT);

        assertThat(profil.nomAffichage()).isEqualTo("Julie Tremblay");
        assertThat(profil.profession()).contains(metier("INFIRMIERE"));
        assertThat(profil.libelleProfession(professions)).contains("Infirmière ou infirmier — soins à domicile");
        assertThat(profil.modifieA()).contains(MAINTENANT);
    }

    @Test
    @DisplayName("« Autre » avec précision affiche la précision seule")
    void professionAutre() {
        ProfilUtilisateur profil = profil();

        profil.decrire("Camille Roy", metier("AUTRE"), "Agente de planification", MAINTENANT);

        // « Autre — Agente de planification » ne dit rien de plus que la précision, et occupe deux
        // fois la place dans une liste que l'usager parcourt du regard.
        assertThat(profil.libelleProfession(professions)).contains("Agente de planification");
    }

    @Test
    @DisplayName("refuse un nom porteur de caractères de mise en forme")
    void nomAvecCaractereDeControle() {
        ProfilUtilisateur profil = profil();

        // Un nom contenant un retour à la ligne pourrait imiter une mention du système dans une
        // liste où le titre est affiché à côté.
        assertThatThrownBy(() ->
                profil.decrire("Équipe de soins\nDocteur", metier("MEDECIN"), null, MAINTENANT))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("refuse un nom vide")
    void nomVide() {
        assertThatThrownBy(() -> profil().decrire("   ", metier("INFIRMIERE"), null, MAINTENANT))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("la photo se dépose et se reprend sans condition")
    void photoDeposeePuisRetiree() {
        ProfilUtilisateur profil = profil();
        ProfilUtilisateur.Photo photo =
                new ProfilUtilisateur.Photo(new byte[] {1, 2, 3}, "image/png", MAINTENANT);

        profil.deposerLaPhoto(photo, MAINTENANT);
        assertThat(profil.photo()).isPresent();

        profil.retirerLaPhoto(MAINTENANT.plusSeconds(60));

        // Une image de soi qu'on ne pourrait pas reprendre serait une publication définitive, ce
        // que personne n'accepte en connaissance de cause.
        assertThat(profil.photo()).isEmpty();
    }

    @Test
    @DisplayName("la photo conservée ne partage pas son tableau avec l'appelant")
    void photoImmuable() {
        byte[] octets = {1, 2, 3};
        ProfilUtilisateur.Photo photo =
                new ProfilUtilisateur.Photo(octets, "image/png", MAINTENANT);

        octets[0] = 42;

        // Sans copie, modifier le tableau après coup changerait la photo enregistrée — une
        // mutation à distance que rien ne signalerait.
        assertThat(photo.contenu()[0]).isEqualTo((byte) 1);
    }

    @Test
    @DisplayName("refuse une photo au-delà de la taille admise")
    void photoTropLourde() {
        byte[] enorme = new byte[ProfilUtilisateur.OCTETS_MAXIMUM + 1];

        assertThatThrownBy(() ->
                new ProfilUtilisateur.Photo(enorme, "image/png", MAINTENANT))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("la profession ne décide d'aucun droit")
    void professionSansPouvoir() {
        ProfilUtilisateur profil = profil();

        assertThatCode(() -> profil.decrire("Qui que ce soit", metier("MEDECIN"), null, MAINTENANT))
                .doesNotThrowAnyException();

        // Se déclarer médecin est possible — et sans effet : l'accès vient des habilitations et des
        // consentements. Si la profession commandait un droit, ce test devrait échouer.
        assertThat(professions.valeur(profil.profession().orElseThrow())
                .attributVrai(ProfilUtilisateur.ATTRIBUT_SOIGNANTE)).isTrue();
        assertThat(profil.identifiantUtilisateur()).isEqualTo("inf.tremblay");
    }

    @Nested
    @DisplayName("Ce que le profil refuse, et ce qu'il restitue")
    class RefusEtRestitution {

        @Test
        @DisplayName("un profil porte toujours son titulaire et son établissement")
        void exigeTitulaireEtEtablissement() {
            assertThatThrownBy(() -> ProfilUtilisateur.parDefaut(null, ETABLISSEMENT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("titulaire");
            assertThatThrownBy(() -> ProfilUtilisateur.parDefaut("  ", ETABLISSEMENT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ProfilUtilisateur.parDefaut("inf.tremblay", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("établissement");
        }

        @Test
        @DisplayName("une photo sans contenu, sans type ou sans date n'en est pas une")
        void photoIncomplete() {
            /*
             * Une photo vide s'afficherait comme un cadre brisé à côté du nom, dans une liste de
             * correspondants où l'on choisit qui appeler — ce qui se lit comme un compte défectueux
             * plutôt que comme une photo manquante.
             */
            assertThatThrownBy(() -> new ProfilUtilisateur.Photo(null, "image/webp", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("sans contenu");
            assertThatThrownBy(() -> new ProfilUtilisateur.Photo(new byte[0], "image/webp", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ProfilUtilisateur.Photo(new byte[] {1}, null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("type");
            assertThatThrownBy(() -> new ProfilUtilisateur.Photo(new byte[] {1}, " ", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ProfilUtilisateur.Photo(new byte[] {1}, "image/webp", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("dépôt");
        }

        @Test
        @DisplayName("un nom absent est refusé, nul comme vide")
        void nomAbsent() {
            ProfilUtilisateur profil = ProfilUtilisateur.parDefaut("inf.tremblay", ETABLISSEMENT);

            assertThatThrownBy(() -> profil.decrire(null, metier("INFIRMIERE"), null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> profil.decrire("   ", metier("INFIRMIERE"), null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("le nom affiché tient en 120 caractères, la borne comprise")
        void nomBorne() {
            // Au-delà, il déborde de la colonne où il s'affiche et recouvre l'état de présence du
            // correspondant, à droite — le seul indice qui dise si l'appel a une chance d'aboutir.
            ProfilUtilisateur profil = ProfilUtilisateur.parDefaut("inf.tremblay", ETABLISSEMENT);

            profil.decrire("N".repeat(120), metier("INFIRMIERE"), null, MAINTENANT);
            assertThat(profil.nomAffichage()).hasSize(120);

            assertThatThrownBy(() -> profil.decrire("N".repeat(121), metier("INFIRMIERE"), null,
                    MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("120");
        }

        @Test
        @DisplayName("reconstitué sans nom ni métier, il retombe sur l'identifiant et la valeur générique")
        void reconstituerSansNomNiProfession() {
            /*
             * Les profils antérieurs à cet écran n'en ont pas. Afficher un nom vide laisserait une
             * ligne anonyme dans la liste des correspondants ; retomber sur l'identifiant permet au
             * moins de reconnaître la personne.
             */
            for (String nom : new String[] {null, "   "}) {
                ProfilUtilisateur recharge = ProfilUtilisateur.reconstituer("inf.tremblay",
                        ETABLISSEMENT, nom, null, null, null, null);

                assertThat(recharge.nomAffichage()).isEqualTo("inf.tremblay");
                assertThat(recharge.profession()).isEmpty();
                assertThat(recharge.libelleProfession(professions)).contains("Autre");
                assertThat(recharge.precisionProfession()).isEmpty();
                assertThat(recharge.photo()).isEmpty();
                assertThat(recharge.modifieA()).isEmpty();
            }
        }

        @Test
        @DisplayName("reconstitué avec tout, il restitue tout")
        void reconstituerComplet() {
            ProfilUtilisateur.Photo photo =
                    new ProfilUtilisateur.Photo(new byte[] {1, 2}, "image/webp", MAINTENANT);

            ProfilUtilisateur recharge = ProfilUtilisateur.reconstituer("inf.tremblay",
                    ETABLISSEMENT, "Louise Tremblay", metier("INFIRMIERE"), "Soins à domicile",
                    photo, MAINTENANT);

            assertThat(recharge.nomAffichage()).isEqualTo("Louise Tremblay");
            assertThat(recharge.profession()).contains(metier("INFIRMIERE"));
            assertThat(recharge.precisionProfession()).contains("Soins à domicile");
            assertThat(recharge.photo()).isPresent();
            assertThat(recharge.modifieA()).contains(MAINTENANT);
            assertThat(recharge.etablissement()).isEqualTo(ETABLISSEMENT);
            assertThat(recharge.identifiantUtilisateur()).isEqualTo("inf.tremblay");
        }
    }
}
