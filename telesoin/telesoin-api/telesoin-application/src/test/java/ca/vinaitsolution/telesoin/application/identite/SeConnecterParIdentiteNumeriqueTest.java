package ca.vinaitsolution.telesoin.application.identite;

import static ca.vinaitsolution.telesoin.application.identite.AuthentificationEnMemoire.EMPREINTES;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.IdentiteNumeriqueEnMemoire;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.EchelleDeGarantie;
import ca.vinaitsolution.telesoin.domain.identite.FederationCitoyenne;
import ca.vinaitsolution.telesoin.domain.identite.GarantieDIdentiteInsuffisante;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteAttestee;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteNumeriqueNonLiee;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.PolitiqueDAuthentification;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.identite.SujetInstitutionnel;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Connexion par l'identité numérique citoyenne (US-649, ADR-0264) — ce qu'elle ne doit jamais permettre : lier à la
 * volée, ouvrir un compte du personnel ou d'un autre établissement, contourner une désactivation, ou tenir une garantie
 * trop faible pour un second facteur.
 */
@DisplayName("Connexion par l'identité numérique citoyenne (US-649; devis 18.1, 18.4, 18.7, 18.12)")
class SeConnecterParIdentiteNumeriqueTest {

    private static final IdentifiantEtablissement SQ_CN = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement SQ_AT = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2026-12-14T14:00:00Z");
    private static final String EMETTEUR = "https://id.exemple/realms/citoyen";
    private static final String FICHE = UUID.nameUUIDFromBytes("rita".getBytes()).toString();

    private final IdentiteNumeriqueEnMemoire identite = new IdentiteNumeriqueEnMemoire();
    private AuthentificationEnMemoire memoire;
    private SeConnecterParIdentiteNumerique seConnecter;

    private static FederationCitoyenne federation(IdentifiantEtablissement ici, String libelle, String hote,
                                                  boolean active) {
        return FederationCitoyenne.declarer(new FederationCitoyenne.Declaration(ici, libelle,
                        URI.create("https://" + hote + "/realms/citoyen"), "telesoin",
                        new ReferenceDeSecret("env:OIDC_CITOYEN"), List.of(), null, active),
                new EchelleDeGarantie(List.of("loa1", "loa2", "loa3")), "loa2", "exploitant", MAINTENANT);
    }

    @BeforeEach
    void preparer() {
        memoire = new AuthentificationEnMemoire();
        Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
        memoire.etablissements.enregistrer(Etablissement.inscrire(SQ_CN, "Capitale-Nationale", "essai", MAINTENANT));
        memoire.etablissements.enregistrer(Etablissement.inscrire(SQ_AT, "Abitibi", "essai", MAINTENANT));
        compte("u7kq-3mpx-9w", FICHE, SQ_CN, Role.ROLE_TS_USAGER);
        compte("proche-1", "proche-1", SQ_CN, Role.ROLE_TS_PROCHE);
        compte("inf.tremblay", null, SQ_CN, Role.ROLE_TS_INTERVENANT);
        compte("u-abitibi", "u-abitibi", SQ_AT, Role.ROLE_TS_USAGER);
        identite.enregistrer(federation(SQ_CN, "Identité numérique — Capitale-Nationale", "id.exemple", true));
        identite.enregistrer(federation(SQ_AT, "Identité numérique — Abitibi", "id.exemple", false));
        AtomicInteger tirage = new AtomicInteger();
        seConnecter = new SeConnecterParIdentiteNumerique(new SeConnecterParIdentiteNumerique.Federation(identite,
                identite.fournisseur(), () -> "alea-%040d".formatted(tirage.incrementAndGet()), identite),
                memoire.comptes, memoire.ouvrirUneSession(horloge), memoire.encadrement(horloge));
    }

    private void compte(String identifiant, String metier, IdentifiantEtablissement ici, Role role) {
        memoire.comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, metier, ici,
                "Compte " + identifiant, Set.of(role), EMPREINTES.calculer("x"), false), MAINTENANT));
    }

    private static SujetInstitutionnel sujet(String valeur) {
        return new SujetInstitutionnel(EMETTEUR, valeur);
    }

    private void lier(String sujet, String compte) {
        identite.lier(new LiaisonALIdentiteNumerique(SQ_CN, sujet(sujet), compte, MAINTENANT));
    }

    private void attester(String code, String sujet, String garantie) {
        identite.attestations.put(code, new IdentiteAttestee(sujet, sujet(sujet), MAINTENANT, false, null, garantie));
    }

    private DemandeDeFederation demande() {
        return seConnecter.commencer("SQ-CN").demande();
    }

    private SeConnecterParIdentiteNumerique.Achevement achever(String code) {
        DemandeDeFederation demande = demande();
        return seConnecter.achever(code, demande.etat(), demande);
    }

    @Test
    @DisplayName("la voie tient dans la colonne « voie » du journal (32), sans quoi un refus devient une panne")
    void voieDuJournal() {
        assertThat(SeConnecterParIdentiteNumerique.VOIE).hasSizeLessThanOrEqualTo(32);
    }

    @Test
    @DisplayName("offres : les établissements qui l'ont activée, par libellé; désactivée, elle n'est pas offerte")
    void offres() {
        identite.enregistrer(federation(SQ_AT, "Identité numérique — Abitibi", "id.exemple", true));
        assertThat(seConnecter.offres()).extracting(SeConnecterParIdentiteNumerique.Offre::etablissement)
                .containsExactly("SQ-AT", "SQ-CN");
    }

    @Nested
    @DisplayName("départ")
    class Depart {

        @Test
        @DisplayName("vers le fournisseur citoyen de l'établissement, avec un état, un nonce et un vérificateur neufs")
        void depart() {
            SeConnecterParIdentiteNumerique.Depart depart = seConnecter.commencer("SQ-CN");
            assertThat(depart.adresse()).startsWith("https://id.exemple/realms/citoyen/autoriser?state=");
            assertThat(depart.demande().etablissement()).isEqualTo(SQ_CN);
            assertThat(depart.demande().invite()).isEqualTo(DemandeDeFederation.Invite.CONNEXION);
            assertThat(depart.demande().compteAttendu()).isNull();
        }

        @Test
        @DisplayName("refusé : établissement mal nommé, sans fournisseur citoyen, désactivé, ou fournisseur injoignable")
        void refus() {
            assertThatThrownBy(() -> seConnecter.commencer("pas un code!")).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> seConnecter.commencer("SQ-AT")).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> seConnecter.commencer("SQ-ES")).isInstanceOf(AccesRefuse.class);
            identite.enregistrer(federation(SQ_CN, "En panne", "panne.exemple", true));
            assertThatThrownBy(() -> seConnecter.commencer("SQ-CN")).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("service d'identité numérique");
            assertThat(memoire.journal.contient("départ impossible : FOURNISSEUR_INJOIGNABLE")).isTrue();
        }
    }

    @Nested
    @DisplayName("retour")
    class Retour {

        @Test
        @DisplayName("identité liée, garantie suffisante : session de l'usager, sans second facteur à enrôler")
        void ouverte() {
            lier("sub-rita", "u7kq-3mpx-9w");
            attester("bon", "sub-rita", "loa3");

            SeConnecterParIdentiteNumerique.Achevement fin = achever("bon");

            assertThat(fin.etape().secondFacteurExige()).isFalse();
            OuvrirUneSession.SessionOuverte session = fin.etape().session();
            assertThat(session.identifiant()).as("l'usager est reconnu par sa fiche").isEqualTo(FICHE);
            assertThat(session.identifiantDeConnexion()).isEqualTo("u7kq-3mpx-9w");
            assertThat(session.roles()).containsExactly("ROLE_TS_USAGER");
            assertThat(session.cadre().secondFacteurAEnroler()).isFalse();
            assertThat(session.cadre().etablissementFederation()).isNull();
            assertThat(session.cadre().valableJusqua()).isEqualTo(fin.valableJusqua())
                    .isEqualTo(MAINTENANT.plus(PolitiqueDAuthentification.PAR_DEFAUT.revalidationInstitutionnelle()));
            assertThat(fin.etablissement()).isEqualTo("SQ-CN");
        }

        @Test
        @DisplayName("le proche aussi : son compte est citoyen")
        void proche() {
            lier("sub-helene", "proche-1");
            attester("bon", "sub-helene", "loa2");
            assertThat(achever("bon").etape().session().roles()).containsExactly("ROLE_TS_PROCHE");
        }

        @Test
        @DisplayName("aucune liaison à la volée : l'identité non liée est renvoyée à son lien d'invitation")
        void nonLiee() {
            attester("bon", "sub-inconnu", "loa3");
            assertThatThrownBy(() -> achever("bon")).isInstanceOf(IdentiteNumeriqueNonLiee.class);
            assertThat(identite.liaisons()).isEmpty();
            assertThat(memoire.journal.contient("identité non liée")).isTrue();
        }

        @Test
        @DisplayName("jamais un compte du personnel, d'un autre établissement, ni un compte disparu, même lié")
        void horsDuPublicCitoyen() {
            lier("sub-inf", "inf.tremblay");
            lier("sub-ailleurs", "u-abitibi");
            lier("sub-fantome", "compte-efface");
            attester("inf", "sub-inf", "loa3");
            attester("ailleurs", "sub-ailleurs", "loa3");
            attester("fantome", "sub-fantome", "loa3");
            for (String code : List.of("inf", "ailleurs", "fantome")) {
                assertThatThrownBy(() -> achever(code)).isInstanceOf(AccesRefuse.class)
                        .isNotInstanceOf(IdentiteNumeriqueNonLiee.class);
            }
            assertThat(memoire.journal.contient("liaison sans compte citoyen")).isTrue();
        }

        @Test
        @DisplayName("un compte désactivé, ou un établissement suspendu, reste fermé")
        void fermes() {
            lier("sub-rita", "u7kq-3mpx-9w");
            attester("bon", "sub-rita", "loa3");
            memoire.comptes.parIdentifiantDeConnexion("u7kq-3mpx-9w").orElseThrow().desactiver();
            assertThatThrownBy(() -> achever("bon")).isInstanceOf(AccesRefuse.class);
            assertThat(memoire.journal.contient("compte désactivé ou verrouillé")).isTrue();

            lier("sub-helene", "proche-1");
            attester("proche", "sub-helene", "loa3");
            DemandeDeFederation demande = demande();
            memoire.etablissements.enregistrer(memoire.etablissements.parIdentifiant(SQ_CN).orElseThrow().suspendre());
            assertThatThrownBy(() -> seConnecter.achever("proche", demande.etat(), demande))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("garantie trop faible : le second facteur local la remplace s'il est actif")
        void garantieFaibleAvecSecondFacteur() {
            lier("sub-rita", "u7kq-3mpx-9w");
            attester("faible", "sub-rita", "loa1");
            memoire.facteurs.enregistrer(AuthentificationEnMemoire.facteurActif("u7kq-3mpx-9w", MAINTENANT));

            SeConnecterParIdentiteNumerique.Achevement fin = achever("faible");

            assertThat(fin.etape().secondFacteurExige()).isTrue();
            assertThat(fin.etape().session()).isNull();
            assertThat(fin.etape().identifiantCompte()).isEqualTo("u7kq-3mpx-9w");
            assertThat(fin.valableJusqua()).isNull();
        }

        @Test
        @DisplayName("garantie trop faible ou absente, sans second facteur : refusée, la personne utilise son mot de passe")
        void garantieFaibleSansSecondFacteur() {
            lier("sub-rita", "u7kq-3mpx-9w");
            attester("faible", "sub-rita", "loa1");
            attester("aucune", "sub-rita", null);
            assertThatThrownBy(() -> achever("faible")).isInstanceOf(GarantieDIdentiteInsuffisante.class);
            assertThatThrownBy(() -> achever("aucune")).isInstanceOf(GarantieDIdentiteInsuffisante.class);
            assertThat(memoire.journal.contient("garantie insuffisante")).isTrue();
        }

        @Test
        @DisplayName("retour falsifié, échu, rejoué ou sans code; jeton refusé; fournisseur désactivé entre-temps")
        void refus() {
            lier("sub-rita", "u7kq-3mpx-9w");
            attester("bon", "sub-rita", "loa3");
            DemandeDeFederation demande = demande();
            assertThatThrownBy(() -> seConnecter.achever("bon", demande.etat(), null)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> seConnecter.achever("bon", "autre-etat", demande))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> seConnecter.achever(null, demande.etat(), demande))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> seConnecter.achever(" ", demande.etat(), demande))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> seConnecter.achever("inconnu", demande.etat(), demande))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(memoire.journal.contient("jeton refusé : SIGNATURE_INVALIDE")).isTrue();

            DemandeDeFederation echue = new DemandeDeFederation(SQ_CN, demande.etat(), demande.nonce(),
                    demande.verificateur(), DemandeDeFederation.Invite.CONNEXION,
                    MAINTENANT.minus(DemandeDeFederation.VALIDITE), null);
            assertThatThrownBy(() -> seConnecter.achever("bon", echue.etat(), echue)).isInstanceOf(AccesRefuse.class);

            identite.enregistrer(federation(SQ_CN, "Désactivée", "id.exemple", false));
            assertThatThrownBy(() -> seConnecter.achever("bon", demande.etat(), demande))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(memoire.journal.contient("identité numérique non offerte")).isTrue();
            assertThat(memoire.journal.contient(
                    "INCONNU|fournisseur-citoyen|" + SeConnecterParIdentiteNumerique.VOIE)).isTrue();
        }
    }
}
