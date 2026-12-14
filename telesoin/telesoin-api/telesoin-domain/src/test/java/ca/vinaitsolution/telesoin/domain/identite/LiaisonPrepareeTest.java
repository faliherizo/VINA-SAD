package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.IdentiteAttestee.AttributsDuLocataire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Liaison institutionnelle préparée par l'administration (ADR-0261)")
class LiaisonPrepareeTest {

    private static final IdentifiantEtablissement SQ_AT = new IdentifiantEtablissement("SQ-AT");
    private static final Instant MAINTENANT = Instant.parse("2026-12-13T14:00:00Z");
    private static final String TID = "5a9b0c1d-2e3f-4a5b-8c6d-7e8f9a0b1c2d";
    private static final String EMETTEUR = "https://login.microsoftonline.com/" + TID + "/v2.0";
    private static final String OID = "11111111-1111-4111-8111-111111111111";
    private static final SignatureDeVersion ADMINISTRATION = new SignatureDeVersion("adm.abitibi", MAINTENANT);
    private static final LocataireEntra LOCATAIRE = new LocataireEntra(TID);

    private static AttenteDeLiaison parObjet(String oid) {
        return new AttenteDeLiaison(EMETTEUR, LOCATAIRE, new ObjetEntra(oid), null);
    }

    private static LiaisonPreparee preparee(String compte, AttenteDeLiaison attente) {
        return LiaisonPreparee.preparer(UUID.randomUUID(), compte, attente,
                new LiaisonPreparee.Preparation(SQ_AT, ADMINISTRATION, Duration.ofDays(30)));
    }

    private static IdentiteAttestee jeton(String sub, String tid, String oid) {
        return new IdentiteAttestee("inf.tremblay", new SujetInstitutionnel(EMETTEUR, sub), MAINTENANT, true,
                new AttributsDuLocataire(tid, oid, List.of()));
    }

    @Nested
    @DisplayName("identifiant d'objet Entra ID")
    class Objet {

        @Test
        @DisplayName("un GUID, ramené en minuscules; tout autre texte est refusé avec un exemple")
        void forme() {
            assertThat(new ObjetEntra(" 11111111-1111-4111-8111-11111111111A ").valeur())
                    .isEqualTo("11111111-1111-4111-8111-11111111111a");
            assertThatThrownBy(() -> new ObjetEntra("julie.tremblay@sante.quebec"))
                    .isInstanceOf(LiaisonPrepareeImpossible.class).hasMessageContaining("GUID");
            assertThatThrownBy(() -> new ObjetEntra(null)).isInstanceOf(LiaisonPrepareeImpossible.class);
        }

        @Test
        @DisplayName("facultatif à la saisie; concorde avec le oid du jeton sans égard à la casse")
        void saisieEtConcordance() {
            assertThat(ObjetEntra.ouAucun(null)).isNull();
            assertThat(ObjetEntra.ouAucun("  ")).isNull();
            ObjetEntra objet = ObjetEntra.ouAucun(OID);
            assertThat(objet.concordeAvec(OID.toUpperCase())).isTrue();
            assertThat(objet.concordeAvec("22222222-2222-4222-8222-222222222222")).isFalse();
            assertThat(objet.concordeAvec(null)).isFalse();
        }
    }

    @Nested
    @DisplayName("identité attendue")
    class Attente {

        @Test
        @DisplayName("exige le fournisseur de l'établissement, et un oid ou un sujet de 255 caractères au plus")
        void forme() {
            assertThatThrownBy(() -> new AttenteDeLiaison(null, null, new ObjetEntra(OID), null))
                    .isInstanceOf(LiaisonPrepareeImpossible.class).hasMessageContaining("fournisseur");
            assertThatThrownBy(() -> new AttenteDeLiaison(" ", null, new ObjetEntra(OID), null))
                    .isInstanceOf(LiaisonPrepareeImpossible.class);
            assertThatThrownBy(() -> new AttenteDeLiaison("https://" + "x".repeat(510), null, new ObjetEntra(OID),
                    null)).isInstanceOf(LiaisonPrepareeImpossible.class);
            assertThatThrownBy(() -> new AttenteDeLiaison(EMETTEUR, null, null, "  "))
                    .isInstanceOf(LiaisonPrepareeImpossible.class).hasMessageContaining("Object ID");
            assertThatThrownBy(() -> new AttenteDeLiaison(EMETTEUR, null, null, "s".repeat(256)))
                    .isInstanceOf(LiaisonPrepareeImpossible.class).hasMessageContaining("255");
            AttenteDeLiaison parSujet = new AttenteDeLiaison(EMETTEUR + "/", null, null, " sub-1 ");
            assertThat(parSujet.emetteur()).isEqualTo(EMETTEUR);
            assertThat(parSujet.sujet()).isEqualTo("sub-1");
            assertThat(parSujet.sujetAttendu()).isEqualTo(new SujetInstitutionnel(EMETTEUR, "sub-1"));
            assertThat(parObjet(OID).sujetAttendu()).isNull();
        }

        @Test
        @DisplayName("attestée par le même émetteur, le même locataire et chaque identifiant attendu")
        void attestation() {
            AttenteDeLiaison deux = new AttenteDeLiaison(EMETTEUR, LOCATAIRE, new ObjetEntra(OID), "sub-1");
            AttributsDuLocataire bons = new AttributsDuLocataire(TID, OID, List.of());
            assertThat(deux.estAttesteePar(new SujetInstitutionnel(EMETTEUR + "/", "sub-1"), bons)).isTrue();
            assertThat(deux.estAttesteePar(new SujetInstitutionnel("https://autre.exemple", "sub-1"), bons)).isFalse();
            assertThat(deux.estAttesteePar(new SujetInstitutionnel(EMETTEUR, "sub-1"),
                    new AttributsDuLocataire("99999999-9999-4999-8999-999999999999", OID, List.of()))).isFalse();
            assertThat(deux.estAttesteePar(new SujetInstitutionnel(EMETTEUR, "sub-1"),
                    new AttributsDuLocataire(TID, null, List.of()))).as("oid attendu, absent du jeton").isFalse();
            assertThat(deux.estAttesteePar(new SujetInstitutionnel(EMETTEUR, "sub-2"), bons)).isFalse();
            AttenteDeLiaison horsEntra = new AttenteDeLiaison(EMETTEUR, null, null, "sub-1");
            assertThat(horsEntra.estAttesteePar(new SujetInstitutionnel(EMETTEUR, "sub-1"), AttributsDuLocataire.AUCUN))
                    .isTrue();
        }

        @Test
        @DisplayName("deux attentes se recoupent par le même oid ou le même sujet, chez le même émetteur")
        void recoupement() {
            AttenteDeLiaison parSujet = new AttenteDeLiaison(EMETTEUR, null, null, "sub-1");
            assertThat(parObjet(OID).recoupe(parObjet(OID))).isTrue();
            assertThat(parObjet(OID).recoupe(parObjet("22222222-2222-4222-8222-222222222222"))).isFalse();
            assertThat(parSujet.recoupe(new AttenteDeLiaison(EMETTEUR, null, new ObjetEntra(OID), "sub-1"))).isTrue();
            assertThat(parSujet.recoupe(parObjet(OID))).isFalse();
            assertThat(parObjet(OID).recoupe(new AttenteDeLiaison("https://autre.exemple", null, new ObjetEntra(OID),
                    null))).isFalse();
        }
    }

    @Nested
    @DisplayName("cycle de vie")
    class CycleDeVie {

        @Test
        @DisplayName("préparée pour la validité de l'établissement, elle attend jusqu'à son échéance")
        void attente() {
            LiaisonPreparee liaison = preparee("inf.tremblay.at", parObjet(OID));
            assertThat(liaison.expireLe()).isEqualTo(MAINTENANT.plus(Duration.ofDays(30)));
            assertThat(liaison.estOuverte()).isTrue();
            assertThat(liaison.close()).isEmpty();
            assertThat(liaison.estEnAttenteA(MAINTENANT.plus(Duration.ofDays(29)))).isTrue();
            assertThat(liaison.estEnAttenteA(MAINTENANT.plus(Duration.ofDays(30)))).isFalse();
            assertThat(liaison.estAttesteePar(jeton("sub-x", TID, OID), MAINTENANT)).isTrue();
            assertThat(liaison.estAttesteePar(jeton("sub-x", TID, OID), MAINTENANT.plus(Duration.ofDays(31))))
                    .as("échue, elle n'ouvre plus rien").isFalse();
        }

        @Test
        @DisplayName("consommée à la connexion, signée du compte; elle ne sert qu'une fois")
        void consommation() {
            LiaisonPreparee consommee = preparee("inf.tremblay.at", parObjet(OID)).consommer(MAINTENANT.plusSeconds(60));
            assertThat(consommee.close()).contains(new LiaisonPreparee.Cloture(IssueDeLiaisonPreparee.CONSOMMEE,
                    new SignatureDeVersion("inf.tremblay.at", MAINTENANT.plusSeconds(60))));
            assertThat(consommee.estEnAttenteA(MAINTENANT)).isFalse();
            assertThatThrownBy(() -> consommee.consommer(MAINTENANT.plusSeconds(120)))
                    .isInstanceOf(LiaisonPrepareeImpossible.class).hasMessageContaining("n'attend plus");
        }

        @Test
        @DisplayName("révoquée par l'administration tant qu'elle attend; échue, elle se clôt comme telle au remplacement")
        void revocationEtEcheance() {
            LiaisonPreparee liaison = preparee("inf.tremblay.at", parObjet(OID));
            assertThat(liaison.revoquer(ADMINISTRATION).close().orElseThrow().issue())
                    .isEqualTo(IssueDeLiaisonPreparee.REVOQUEE);
            assertThatThrownBy(() -> liaison.constaterLEcheance(ADMINISTRATION))
                    .as("encore en attente").isInstanceOf(LiaisonPrepareeImpossible.class);
            SignatureDeVersion plusTard = new SignatureDeVersion("adm.abitibi", MAINTENANT.plus(Duration.ofDays(40)));
            assertThatThrownBy(() -> liaison.revoquer(plusTard)).isInstanceOf(LiaisonPrepareeImpossible.class);
            LiaisonPreparee echue = liaison.constaterLEcheance(plusTard);
            assertThat(echue.close().orElseThrow().issue()).isEqualTo(IssueDeLiaisonPreparee.ECHUE);
            assertThatThrownBy(() -> echue.constaterLEcheance(plusTard)).as("déjà close")
                    .isInstanceOf(LiaisonPrepareeImpossible.class);
        }

        @Test
        @DisplayName("complète : établissement, compte, identité attendue, préparation et échéance ultérieure")
        void complete() {
            UUID id = UUID.randomUUID();
            AttenteDeLiaison attente = parObjet(OID);
            Instant echeance = MAINTENANT.plusSeconds(1);
            List<Runnable> incompletes = Arrays.asList(
                    () -> new LiaisonPreparee(null, SQ_AT, "c", attente, ADMINISTRATION, echeance, null),
                    () -> new LiaisonPreparee(id, null, "c", attente, ADMINISTRATION, echeance, null),
                    () -> new LiaisonPreparee(id, SQ_AT, null, attente, ADMINISTRATION, echeance, null),
                    () -> new LiaisonPreparee(id, SQ_AT, " ", attente, ADMINISTRATION, echeance, null),
                    () -> new LiaisonPreparee(id, SQ_AT, "c", null, ADMINISTRATION, echeance, null),
                    () -> new LiaisonPreparee(id, SQ_AT, "c", attente, null, echeance, null),
                    () -> new LiaisonPreparee(id, SQ_AT, "c", attente, ADMINISTRATION, null, null),
                    () -> new LiaisonPreparee(id, SQ_AT, "c", attente, ADMINISTRATION, MAINTENANT, null),
                    () -> new LiaisonPreparee.Cloture(null, ADMINISTRATION),
                    () -> new LiaisonPreparee.Cloture(IssueDeLiaisonPreparee.REVOQUEE, null));
            incompletes.forEach(incomplete -> assertThatThrownBy(incomplete::run)
                    .isInstanceOf(LiaisonPrepareeImpossible.class));
        }
    }

    @Nested
    @DisplayName("liaisons ouvertes d'un établissement")
    class Ouvertes {

        @Test
        @DisplayName("seules les ouvertes comptent; celle d'un compte se retrouve, échue ou non")
        void ouvertes() {
            LiaisonPreparee ouverte = preparee("inf.tremblay.at", parObjet(OID));
            LiaisonPreparee close = preparee("inf.cote.at", parObjet("22222222-2222-4222-8222-222222222222"))
                    .revoquer(ADMINISTRATION);
            LiaisonsPreparees liaisons = new LiaisonsPreparees(List.of(ouverte, close));
            assertThat(liaisons.ouvertes()).containsExactly(ouverte);
            assertThat(liaisons.duCompte("inf.tremblay.at")).contains(ouverte);
            assertThat(liaisons.duCompte("inf.cote.at")).isEmpty();
            assertThat(new LiaisonsPreparees(null).ouvertes()).isEmpty();
        }

        @Test
        @DisplayName("le jeton ouvre la seule liaison qui l'attend; deux concordantes, aucune")
        void attestation() {
            LiaisonPreparee tremblay = preparee("inf.tremblay.at", parObjet(OID));
            LiaisonPreparee cote = preparee("inf.cote.at", parObjet("22222222-2222-4222-8222-222222222222"));
            assertThat(new LiaisonsPreparees(List.of(tremblay, cote)).attesteePar(jeton("s", TID, OID), MAINTENANT))
                    .contains(tremblay);
            assertThat(new LiaisonsPreparees(List.of(cote)).attesteePar(jeton("s", TID, OID), MAINTENANT)).isEmpty();
            LiaisonPreparee doublon = preparee("inf.tremblay.bis", parObjet(OID));
            assertThat(new LiaisonsPreparees(List.of(tremblay, doublon)).attesteePar(jeton("s", TID, OID), MAINTENANT))
                    .as("ambiguë : la personne n'entre dans aucun des deux comptes").isEmpty();
        }

        @Test
        @DisplayName("une identité attendue ailleurs l'est par un autre compte, et tant que sa liaison attend")
        void attendueAilleurs() {
            LiaisonPreparee tremblay = preparee("inf.tremblay.at", parObjet(OID));
            LiaisonsPreparees liaisons = new LiaisonsPreparees(List.of(tremblay));
            assertThat(liaisons.attendueAilleurs(parObjet(OID), "inf.autre", MAINTENANT)).isTrue();
            assertThat(liaisons.attendueAilleurs(parObjet(OID), "inf.tremblay.at", MAINTENANT)).isFalse();
            assertThat(liaisons.attendueAilleurs(parObjet(OID), "inf.autre", MAINTENANT.plus(Duration.ofDays(31))))
                    .isFalse();
            assertThat(liaisons.attendueAilleurs(parObjet("22222222-2222-4222-8222-222222222222"), "inf.autre",
                    MAINTENANT)).isFalse();
        }
    }
}
