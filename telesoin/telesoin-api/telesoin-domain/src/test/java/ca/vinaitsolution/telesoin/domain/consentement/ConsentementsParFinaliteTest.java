package ca.vinaitsolution.telesoin.domain.consentement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Preuve;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Consentements par finalité (critère 16.18)")
class ConsentementsParFinaliteTest {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(new UUID(0x75, 1));
    private static final IdentifiantValeur OBJETS = new IdentifiantValeur(new UUID(0x75, 10));
    private static final IdentifiantValeur RECHERCHE = new IdentifiantValeur(new UUID(0x75, 11));
    private static final IdentifiantValeur VERBAL = new IdentifiantValeur(new UUID(0x75, 20));
    private static final Instant T0 = Instant.parse("2027-03-01T14:00:00Z");

    private static Preuve preuve(Instant quand, String version) {
        return new Preuve(quand, "inf.tremblay", VERBAL, version, null);
    }

    private static HistoriqueDuConsentement historique(List<DeclarationDeConsentement> declarations) {
        return new HistoriqueDuConsentement(CAPITALE, USAGER, OBJETS, declarations);
    }

    /** L'historique après une suite de déclarations admises, chacune une heure après la précédente. */
    private static HistoriqueDuConsentement apres(Nature... natures) {
        List<DeclarationDeConsentement> lignes = new ArrayList<>();
        for (int rang = 0; rang < natures.length; rang++) {
            lignes.add(historique(lignes).declarer(UUID.randomUUID(), natures[rang],
                    preuve(T0.plus(Duration.ofHours(rang)), "v" + rang)));
        }
        return historique(lignes);
    }

    private static ValeurDeReferentiel valeur(IdentifiantValeur id, boolean active, Map<String, String> attributs) {
        return new ValeurDeReferentiel(id, CAPITALE, FinaliteDeConsentement.REFERENTIEL, "F" + id.valeur().getLeastSignificantBits(),
                Libelles.francais("Objets connectés"), 0, active, null, new TreeMap<>(attributs), null);
    }

    @Nested
    @DisplayName("la preuve")
    class LaPreuve {

        @Test
        @DisplayName("porte l'instant, la personne, le moyen, la version et le motif, nettoyés")
        void complete() {
            Preuve preuve = new Preuve(T0, "  inf.tremblay ", VERBAL, " CIUSSS-F12 v3 ", " parle à sa fille ");

            assertThat(preuve.recueilliPar()).isEqualTo("inf.tremblay");
            assertThat(preuve.versionDuTexteEventuelle()).contains("CIUSSS-F12 v3");
            assertThat(preuve.motifEventuel()).contains("parle à sa fille");
            assertThat(new Preuve(T0, "a", VERBAL, " ", null).versionDuTexteEventuelle()).isEmpty();
            assertThat(new Preuve(T0, "a", VERBAL, null, "").motifEventuel()).isEmpty();
        }

        @Test
        @DisplayName("refuse ce qui manque ou déborde")
        void refuse() {
            assertThatThrownBy(() -> new Preuve(null, "a", VERBAL, "v1", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("instant");
            assertThatThrownBy(() -> new Preuve(T0, " ", VERBAL, "v1", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("identifiée");
            assertThatThrownBy(() -> new Preuve(T0, "a".repeat(129), VERBAL, "v1", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("128");
            assertThatThrownBy(() -> new Preuve(T0, "a", null, "v1", null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("moyen");
            assertThatThrownBy(() -> new Preuve(T0, "a", VERBAL, "v".repeat(65), null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("64");
            assertThatThrownBy(() -> new Preuve(T0, "a", VERBAL, "v1", "m".repeat(513)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("512");
        }
    }

    @Nested
    @DisplayName("une déclaration")
    class UneDeclaration {

        @Test
        @DisplayName("exige ses identifiants, un rang positif, sa nature et sa preuve")
        void exige() {
            UUID id = UUID.randomUUID();
            Preuve preuve = preuve(T0, "v1");
            assertThatThrownBy(() -> new DeclarationDeConsentement(null, CAPITALE, USAGER, OBJETS, 1, Nature.ACCORD, preuve))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DeclarationDeConsentement(id, null, USAGER, OBJETS, 1, Nature.ACCORD, preuve))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DeclarationDeConsentement(id, CAPITALE, null, OBJETS, 1, Nature.ACCORD, preuve))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DeclarationDeConsentement(id, CAPITALE, USAGER, null, 1, Nature.ACCORD, preuve))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DeclarationDeConsentement(id, CAPITALE, USAGER, OBJETS, 0, Nature.ACCORD, preuve))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("rang");
            assertThatThrownBy(() -> new DeclarationDeConsentement(id, CAPITALE, USAGER, OBJETS, 1, null, preuve))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("nature");
            assertThatThrownBy(() -> new DeclarationDeConsentement(id, CAPITALE, USAGER, OBJETS, 1, Nature.ACCORD, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("preuve");
        }

        @Test
        @DisplayName("d'accord ou de refus exige la version du texte; une révocation s'en passe")
        void versionDuTexte() {
            Preuve sansVersion = preuve(T0, null);
            assertThatThrownBy(() -> new DeclarationDeConsentement(UUID.randomUUID(), CAPITALE, USAGER, OBJETS, 1,
                    Nature.ACCORD, sansVersion)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("version");
            assertThatThrownBy(() -> new DeclarationDeConsentement(UUID.randomUUID(), CAPITALE, USAGER, OBJETS, 1,
                    Nature.REFUS, sansVersion)).isInstanceOf(RegleMetierViolee.class);
            assertThat(new DeclarationDeConsentement(UUID.randomUUID(), CAPITALE, USAGER, OBJETS, 2,
                    Nature.REVOCATION, sansVersion).etatApres()).isEqualTo(EtatDuConsentement.REVOQUE);
        }
    }

    @Nested
    @DisplayName("l'historique")
    class LHistorique {

        @Test
        @DisplayName("vide : rien n'est déclaré")
        void vide() {
            HistoriqueDuConsentement vide = historique(List.of());

            assertThat(vide.etat()).isEqualTo(EtatDuConsentement.NON_DECLARE);
            assertThat(vide.derniere()).isEmpty();
            assertThat(vide.declarations()).isEmpty();
        }

        @Test
        @DisplayName("s'ordonne par rang, et l'état est celui de la dernière déclaration")
        void ordonne() {
            HistoriqueDuConsentement complet = apres(Nature.ACCORD, Nature.REVOCATION, Nature.ACCORD);
            List<DeclarationDeConsentement> melangees = new ArrayList<>(complet.declarations());
            java.util.Collections.reverse(melangees);

            HistoriqueDuConsentement relu = historique(melangees);

            assertThat(relu.declarations()).extracting(DeclarationDeConsentement::rang).containsExactly(1, 2, 3);
            assertThat(relu.etat()).isEqualTo(EtatDuConsentement.ACCORDE);
            assertThat(apres(Nature.REFUS).etat()).isEqualTo(EtatDuConsentement.REFUSE);
            assertThat(apres(Nature.ACCORD, Nature.REVOCATION).etat()).isEqualTo(EtatDuConsentement.REVOQUE);
        }

        @Test
        @DisplayName("ne réunit que les déclarations de son usager, de son établissement et de sa finalité")
        void cloisonne() {
            DeclarationDeConsentement accord = apres(Nature.ACCORD).declarations().getFirst();
            DeclarationDeConsentement autreFinalite = new DeclarationDeConsentement(UUID.randomUUID(), CAPITALE, USAGER,
                    RECHERCHE, 1, Nature.ACCORD, preuve(T0, "v1"));
            DeclarationDeConsentement autreUsager = new DeclarationDeConsentement(UUID.randomUUID(), CAPITALE,
                    new IdentifiantUsager(UUID.randomUUID()), OBJETS, 1, Nature.ACCORD, preuve(T0, "v1"));
            DeclarationDeConsentement autreEtablissement = new DeclarationDeConsentement(UUID.randomUUID(),
                    IdentifiantEtablissement.abitibiTemiscamingue(), USAGER, OBJETS, 1, Nature.ACCORD, preuve(T0, "v1"));

            assertThat(historique(List.of(accord)).declarations()).hasSize(1);
            for (DeclarationDeConsentement etrangere : List.of(autreFinalite, autreUsager, autreEtablissement)) {
                assertThatThrownBy(() -> historique(List.of(etrangere)))
                        .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne réunit que");
            }
        }

        @Test
        @DisplayName("numérote la déclaration suivante sans l'ajouter")
        void numerote() {
            HistoriqueDuConsentement accorde = apres(Nature.ACCORD);
            UUID id = UUID.randomUUID();

            DeclarationDeConsentement revocation = accorde.declarer(id, Nature.REVOCATION,
                    new Preuve(T0.plus(Duration.ofDays(3)), "usager", VERBAL, null, null));

            assertThat(revocation.identifiant()).isEqualTo(id);
            assertThat(revocation.rang()).isEqualTo(2);
            assertThat(revocation.usager()).isEqualTo(USAGER);
            assertThat(revocation.etablissement()).isEqualTo(CAPITALE);
            assertThat(revocation.finalite()).isEqualTo(OBJETS);
            assertThat(accorde.declarations()).hasSize(1);
        }

        @Test
        @DisplayName("refuse une déclaration antérieure à la dernière, et l'admet au même instant")
        void chronologie() {
            HistoriqueDuConsentement accorde = apres(Nature.ACCORD);

            assertThatThrownBy(() -> accorde.declarer(UUID.randomUUID(), Nature.REVOCATION,
                    preuve(T0.minusSeconds(1), null))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("précéder");
            assertThat(accorde.declarer(UUID.randomUUID(), Nature.REVOCATION, preuve(T0, null)).rang()).isEqualTo(2);
        }

        @Test
        @DisplayName("exige une nature et une preuve")
        void exigeNatureEtPreuve() {
            HistoriqueDuConsentement vide = historique(List.of());

            assertThatThrownBy(() -> vide.declarer(UUID.randomUUID(), null, preuve(T0, "v1")))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> vide.declarer(UUID.randomUUID(), Nature.ACCORD, null))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("un accord se renouvelle sur une autre version, pas deux fois sur la même")
        void accord() {
            HistoriqueDuConsentement accorde = apres(Nature.ACCORD);
            Instant ensuite = T0.plus(Duration.ofDays(1));

            assertThatThrownBy(() -> accorde.declarer(UUID.randomUUID(), Nature.ACCORD, preuve(ensuite, "v0")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà consenti");
            assertThat(accorde.declarer(UUID.randomUUID(), Nature.ACCORD, preuve(ensuite, "v2")).rang()).isEqualTo(2);
            assertThat(apres(Nature.REFUS).declarer(UUID.randomUUID(), Nature.ACCORD, preuve(ensuite, "v0")).nature())
                    .isEqualTo(Nature.ACCORD);
            assertThat(apres(Nature.ACCORD, Nature.REVOCATION)
                    .declarer(UUID.randomUUID(), Nature.ACCORD, preuve(ensuite, "v0")).rang()).isEqualTo(3);
        }

        @Test
        @DisplayName("un refus se consigne tant que rien n'est accordé, et une fois")
        void refus() {
            Instant ensuite = T0.plus(Duration.ofDays(1));

            assertThat(historique(List.of()).declarer(UUID.randomUUID(), Nature.REFUS, preuve(T0, "v1")).rang()).isOne();
            assertThat(apres(Nature.ACCORD, Nature.REVOCATION)
                    .declarer(UUID.randomUUID(), Nature.REFUS, preuve(ensuite, "v1")).rang()).isEqualTo(3);
            assertThatThrownBy(() -> apres(Nature.ACCORD).declarer(UUID.randomUUID(), Nature.REFUS, preuve(ensuite, "v1")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("se révoque");
            assertThatThrownBy(() -> apres(Nature.REFUS).declarer(UUID.randomUUID(), Nature.REFUS, preuve(ensuite, "v1")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà consigné");
        }

        @Test
        @DisplayName("une révocation ne retire qu'un accord en vigueur")
        void revocation() {
            Instant ensuite = T0.plus(Duration.ofDays(1));

            for (HistoriqueDuConsentement sansAccord : List.of(historique(List.of()), apres(Nature.REFUS),
                    apres(Nature.ACCORD, Nature.REVOCATION))) {
                assertThatThrownBy(() -> sansAccord.declarer(UUID.randomUUID(), Nature.REVOCATION, preuve(ensuite, null)))
                        .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("rien à révoquer");
            }
        }
    }

    @Nested
    @DisplayName("la finalité")
    class LaFinalite {

        @Test
        @DisplayName("se lit par ses attributs, jamais par son code")
        void seLitParSesAttributs() {
            FinaliteDeConsentement objets = FinaliteDeConsentement.depuis(valeur(OBJETS, true, Map.of(
                    FinaliteDeConsentement.ATTRIBUT_TRAITEMENT, "OBJETS_CONNECTES",
                    FinaliteDeConsentement.ATTRIBUT_CONSENTEMENT_EXIGE, "false")));

            assertThat(objets.libelle()).isEqualTo("Objets connectés");
            assertThat(objets.traitement()).contains(TraitementSoumisAuConsentement.OBJETS_CONNECTES);
            assertThat(objets.consentementExige()).isFalse();
            assertThat(objets.gouverne(TraitementSoumisAuConsentement.OBJETS_CONNECTES)).isTrue();
            assertThat(objets.gouverne(TraitementSoumisAuConsentement.RECHERCHE)).isFalse();
        }

        @Test
        @DisplayName("sans attribut : aucun traitement, consentement exigé; désactivée, elle ne gouverne plus rien")
        void defauts() {
            FinaliteDeConsentement nue = FinaliteDeConsentement.depuis(valeur(RECHERCHE, true, Map.of()));
            FinaliteDeConsentement aucune = FinaliteDeConsentement.depuis(valeur(RECHERCHE, true,
                    Map.of(FinaliteDeConsentement.ATTRIBUT_TRAITEMENT, FinaliteDeConsentement.AUCUN_TRAITEMENT)));
            FinaliteDeConsentement desactivee = FinaliteDeConsentement.depuis(valeur(OBJETS, false,
                    Map.of(FinaliteDeConsentement.ATTRIBUT_TRAITEMENT, "OBJETS_CONNECTES")));

            assertThat(nue.traitement()).isEmpty();
            assertThat(nue.consentementExige()).isTrue();
            assertThat(aucune.traitement()).isEmpty();
            assertThat(desactivee.estActive()).isFalse();
            assertThat(desactivee.gouverne(TraitementSoumisAuConsentement.OBJETS_CONNECTES)).isFalse();
        }

        @Test
        @DisplayName("propose « aucun traitement » en premier, puis chaque traitement codé")
        void choix() {
            assertThat(FinaliteDeConsentement.choixDeTraitement()).containsExactly("AUCUN", "COMMUNICATIONS", "PORTAIL",
                    "RECHERCHE", "OBJETS_CONNECTES", "PARTENAIRES");
        }

        @Test
        @DisplayName("juge selon l'état : accord, refus, révocation, et rien de consigné selon qu'elle exige")
        void juge() {
            TraitementSoumisAuConsentement vise = TraitementSoumisAuConsentement.OBJETS_CONNECTES;
            FinaliteDeConsentement exigeante = new FinaliteDeConsentement(OBJETS, "Objets connectés", true,
                    Optional.of(vise), true);
            FinaliteDeConsentement parOpposition = new FinaliteDeConsentement(OBJETS, "Objets connectés", true,
                    Optional.of(vise), false);

            assertThat(exigeante.juger(EtatDuConsentement.ACCORDE, vise).estAdmis()).isTrue();
            assertThat(exigeante.juger(EtatDuConsentement.REFUSE, vise).motif())
                    .isEqualTo("L'usager a refusé de consentir à la finalité « Objets connectés », qui encadre la "
                            + "collecte de mesures par un objet connecté : le traitement est refusé.");
            assertThat(exigeante.juger(EtatDuConsentement.REVOQUE, vise).motif()).contains("a révoqué", "refusé depuis");
            assertThat(exigeante.juger(EtatDuConsentement.NON_DECLARE, vise).motif())
                    .contains("exige le consentement", "aucun n'est consigné");
            assertThat(parOpposition.juger(EtatDuConsentement.NON_DECLARE, vise).estAdmis()).isTrue();
            assertThat(parOpposition.juger(EtatDuConsentement.REVOQUE, vise).estAdmis()).isFalse();
        }
    }

    @Nested
    @DisplayName("la politique")
    class LaPolitique {

        private final TraitementSoumisAuConsentement objetsConnectes = TraitementSoumisAuConsentement.OBJETS_CONNECTES;
        private final FinaliteDeConsentement objets = new FinaliteDeConsentement(OBJETS, "Objets connectés", true,
                Optional.of(objetsConnectes), false);
        private final FinaliteDeConsentement etude = new FinaliteDeConsentement(RECHERCHE, "Étude de télésurveillance",
                true, Optional.of(objetsConnectes), true);

        @Test
        @DisplayName("admet un traitement qu'aucune finalité active ne gouverne")
        void sansFinalite() {
            FinaliteDeConsentement recherche = new FinaliteDeConsentement(RECHERCHE, "Recherche", true,
                    Optional.of(TraitementSoumisAuConsentement.RECHERCHE), true);

            assertThat(PolitiqueDesFinalites.verifier(objetsConnectes, List.of(), List.of()).estAdmis()).isTrue();
            assertThat(PolitiqueDesFinalites.verifier(objetsConnectes, List.of(recherche), List.of()).estAdmis()).isTrue();
        }

        @Test
        @DisplayName("exige toutes les finalités qui gouvernent le traitement; la première qui refuse donne le motif")
        void toutes() {
            DeclarationDeConsentement accordEtude = new DeclarationDeConsentement(UUID.randomUUID(), CAPITALE, USAGER,
                    RECHERCHE, 1, Nature.ACCORD, preuve(T0, "v1"));
            DeclarationDeConsentement refusObjets = new DeclarationDeConsentement(UUID.randomUUID(), CAPITALE, USAGER,
                    OBJETS, 1, Nature.REFUS, preuve(T0, "v1"));

            assertThat(PolitiqueDesFinalites.verifier(objetsConnectes, List.of(objets, etude), List.of()).motif())
                    .contains("Étude de télésurveillance");
            assertThat(PolitiqueDesFinalites.verifier(objetsConnectes, List.of(objets, etude), List.of(accordEtude))
                    .estAdmis()).isTrue();
            assertThat(PolitiqueDesFinalites.verifier(objetsConnectes, List.of(objets, etude),
                    List.of(accordEtude, refusObjets)).motif()).contains("« Objets connectés »", "refusé");
        }

        @Test
        @DisplayName("lit l'état sur la déclaration de plus haut rang de la finalité")
        void etat() {
            HistoriqueDuConsentement revoque = apres(Nature.ACCORD, Nature.REVOCATION);

            assertThat(PolitiqueDesFinalites.etat(OBJETS, revoque.declarations())).isEqualTo(EtatDuConsentement.REVOQUE);
            assertThat(PolitiqueDesFinalites.etat(RECHERCHE, revoque.declarations()))
                    .isEqualTo(EtatDuConsentement.NON_DECLARE);
        }
    }

    @Nested
    @DisplayName("le verdict et le port")
    class LeVerdict {

        @Test
        @DisplayName("un refus porte son motif et le lève; un accord ne lève rien")
        void verdict() {
            assertThat(VerdictDeConsentement.admis().estAdmis()).isTrue();
            VerdictDeConsentement.admis().exiger();
            MotifDeRefus refus = MotifDeRefus.de("refus.domaine.consentement.finalite-refusee",
                    "L'usager a refusé de consentir à la finalité « {{finalite}} », qui encadre {{traitement}} : le "
                            + "traitement est refusé.", ParametreDeRefus.texte("finalite", "Essai"),
                    ParametreDeRefus.texte("traitement", "l'essai"));
            assertThat(VerdictDeConsentement.admis().motif()).isNull();
            assertThat(VerdictDeConsentement.refuse(refus).motif())
                    .isEqualTo("L'usager a refusé de consentir à la finalité « Essai », qui encadre l'essai : le "
                            + "traitement est refusé.");
            assertThatThrownBy(() -> VerdictDeConsentement.refuse(refus).exiger())
                    .isInstanceOf(ConsentementManquant.class).isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("L'usager a refusé de consentir à la finalité « Essai », qui encadre l'essai : le "
                            + "traitement est refusé.")
                    .satisfies(leve -> assertThat(((ConsentementManquant) leve).motif()).contains(refus));
            assertThatThrownBy(() -> VerdictDeConsentement.refuse(null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("exiger et admet découlent de verifier")
        void port() {
            ConsentementsParFinalite refuseTout = (etablissement, usager, traitement) ->
                    VerdictDeConsentement.refuse(MotifDeRefus.de("refus.domaine.consentement.finalite-refusee",
                            "L'usager a refusé de consentir à la finalité « {{finalite}} », qui encadre {{traitement}} : "
                                    + "le traitement est refusé.", ParametreDeRefus.texte("finalite", "Tout"),
                            ParametreDeRefus.texte("traitement", traitement.enClair())));
            ConsentementsParFinalite admetTout = (etablissement, usager, traitement) -> VerdictDeConsentement.admis();

            assertThat(refuseTout.admet(CAPITALE, USAGER, TraitementSoumisAuConsentement.COMMUNICATIONS)).isFalse();
            assertThat(admetTout.admet(CAPITALE, USAGER, TraitementSoumisAuConsentement.COMMUNICATIONS)).isTrue();
            admetTout.exiger(CAPITALE, USAGER, TraitementSoumisAuConsentement.PORTAIL);
            assertThatThrownBy(() -> refuseTout.exiger(CAPITALE, USAGER, TraitementSoumisAuConsentement.PARTENAIRES))
                    .isInstanceOf(ConsentementManquant.class)
                    .hasMessage("L'usager a refusé de consentir à la finalité « Tout », qui encadre l'accès d'un "
                            + "partenaire du réseau au dossier : le traitement est refusé.");
        }
    }
}
