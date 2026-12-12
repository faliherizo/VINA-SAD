package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.a;
import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.dans;
import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.par;
import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.reponse;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.intervention.BrouillonATerminer;
import ca.vinaitsolution.telesoin.application.intervention.LectureDesBrouillonsATerminer;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.questionnaire.CorrectionDeFiche;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotCorrectionsDeFiches;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRetraitsDeVersions;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotSaisiesEnCours;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReponseQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import ca.vinaitsolution.telesoin.domain.questionnaire.SaisieEnCours;
import ca.vinaitsolution.telesoin.domain.questionnaire.StatutDeSaisie;
import ca.vinaitsolution.telesoin.infrastructure.persistance.DepotRetraitsDeVersionsJpa;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Contrat des ports des formulaires en cours (critères 4.5, 4.6, 4.7 et 4.10; US-573; ADR-0229), joué sur chaque SGBD :
 * une saisie se relit telle qu'enregistrée, se réécrit tant qu'elle est en cours, se finalise avec sa fiche, puis se
 * fige; un retrait par version, effectif à sa date; une correction par fiche corrective; « mes brouillons » nomme la
 * saisie par le titre de son formulaire; rien ne franchit l'établissement.
 */
public interface ContratDesFormulairesEnCours extends DocumentationCliniqueDuContratJpa {

    String AUTEUR = "inf.roy";

    DepotSaisiesEnCours depotDesSaisiesEnCours();

    DepotRetraitsDeVersionsJpa depotDesRetraitsDeVersions();

    DepotCorrectionsDeFiches depotDesCorrectionsDeFiches();

    LectureDesBrouillonsATerminer lectureDesBrouillonsATerminer();

    private DepotSaisiesEnCours saisies() {
        return sousLaPortee(DepotSaisiesEnCours.class, depotDesSaisiesEnCours());
    }

    private DepotRetraitsDeVersions retraits() {
        return sousLaPortee(DepotRetraitsDeVersions.class, depotDesRetraitsDeVersions());
    }

    private DepotCorrectionsDeFiches corrections() {
        return sousLaPortee(DepotCorrectionsDeFiches.class, depotDesCorrectionsDeFiches());
    }

    private LectureDesBrouillonsATerminer mesBrouillons() {
        return sousLaPortee(LectureDesBrouillonsATerminer.class, lectureDesBrouillonsATerminer());
    }

    private static SaisieEnCours saisie(IdentifiantEtablissement ici, IdentifiantUsager usager, String code,
                                        int minutes, StatutDeSaisie statut, UUID fiche) {
        return SaisieEnCours.reconstituer(new SaisieEnCours.Etat(UUID.randomUUID(), ici, usager, code, 1, AUTEUR,
                "VISITE", a(0), a(minutes), reponse("poids", "72"), Map.of("poids", new OrigineDuPreremplissage(
                "Mesures", "Poids", "72", a(-60))), statut, fiche, statut == StatutDeSaisie.EN_COURS ? null
                : a(minutes)));
    }

    private SaisieEnCours ouverte(IdentifiantEtablissement ici, IdentifiantUsager usager, String code, int minutes) {
        SaisieEnCours saisie = saisie(ici, usager, code, minutes, StatutDeSaisie.EN_COURS, null);
        saisies().enregistrer(saisie);
        return saisie;
    }

    private static SaisieEnCours reecrite(SaisieEnCours saisie, int minutes, StatutDeSaisie statut, UUID fiche) {
        return SaisieEnCours.reconstituer(new SaisieEnCours.Etat(saisie.identifiant(), saisie.etablissement(),
                saisie.usager(), saisie.codeFormulaire(), saisie.numeroVersion(), saisie.auteur(),
                saisie.contexte().orElse(null), saisie.ouverteA(), a(minutes), reponse("poids", "74"), Map.of(),
                statut, fiche, statut == StatutDeSaisie.EN_COURS ? null : a(minutes)));
    }

    @Test
    @DisplayName("une saisie se relit telle qu'enregistrée, se réécrit en cours, et les plus récentes viennent d'abord")
    default void saisieEnCours() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        SaisieEnCours ancienne = ouverte(ici, usager, "BRADEN", 5);
        SaisieEnCours saisie = ouverte(ici, usager, "BRADEN", 10);
        SaisieEnCours reecrite = reecrite(saisie, 30, StatutDeSaisie.EN_COURS, null);
        saisies().enregistrer(reecrite);

        assertThat(saisies().parIdentifiant(dans(ici), ancienne.identifiant())).get().usingRecursiveComparison()
                .isEqualTo(ancienne);
        assertThat(saisies().parIdentifiant(dans(ici), saisie.identifiant())).get().usingRecursiveComparison()
                .isEqualTo(reecrite);
        assertThat(saisies().deLUsager(dans(ici), usager, 5)).extracting(SaisieEnCours::identifiant)
                .containsExactly(saisie.identifiant(), ancienne.identifiant());
        assertThat(saisies().deLUsager(dans(ici), usager, 1)).hasSize(1);
        assertThat(saisies().parIdentifiant(dans(ici), UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("une saisie se finalise avec sa fiche, puis la base la fige")
    default void finalisation() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        SaisieEnCours saisie = ouverte(ici, usager, "BRADEN", 10);
        ReponseQuestionnaire fiche = new ReponseQuestionnaire(UUID.randomUUID(), usager, ici, "BRADEN", 1, a(20),
                AUTEUR, ModeCollecte.SAISIE_INTERVENANT, reponse("poids", "74"));
        SaisieEnCours finalisee = reecrite(saisie, 20, StatutDeSaisie.FINALISEE, fiche.identifiant());
        saisies().finaliser(finalisee, fiche);

        assertThat(lignes("reponse_questionnaire", "id", fiche.identifiant())).isOne();
        assertThat(saisies().parIdentifiant(dans(ici), saisie.identifiant())).get().usingRecursiveComparison()
                .isEqualTo(finalisee);
        assertThatThrownBy(() -> saisies().enregistrer(reecrite(saisie, 40, StatutDeSaisie.EN_COURS, null)))
                .isInstanceOf(RuntimeException.class);
        assertThat(saisies().parIdentifiant(dans(ici), saisie.identifiant()).orElseThrow().statut())
                .isEqualTo(StatutDeSaisie.FINALISEE);
    }

    @Test
    @DisplayName("un retrait par version; le code cherché se lit en capitales; une version est retirée dès son effet")
    default void retraitsDeVersions() {
        IdentifiantEtablissement ici = etablissementNeuf();
        RetraitDeVersion second = new RetraitDeVersion("BRADEN", 2, ici, a(10), a(9), "pilote", "Remplacé");
        RetraitDeVersion premier = new RetraitDeVersion("BRADEN", 1, ici, a(5), a(4), "pilote", "Périmé");
        retraits().consigner(second);
        retraits().consigner(premier);

        assertThat(retraits().retraits(dans(ici), " braden ")).containsExactly(premier, second);
        assertThat(retraits().retraits(dans(ici), null)).isEmpty();
        assertThatThrownBy(() -> retraits().consigner(new RetraitDeVersion("BRADEN", 1, ici, a(20), a(20), "pilote",
                "Encore"))).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(sous(ici, () -> depotDesRetraitsDeVersions().estRetiree(ici, "BRADEN", 1, a(5)))).isTrue();
        assertThat(sous(ici, () -> depotDesRetraitsDeVersions().estRetiree(ici, "BRADEN", 2, a(5)))).isFalse();
        assertThat(sous(ici, () -> depotDesRetraitsDeVersions().estRetiree(ici, "BRADEN", 3, a(50)))).isFalse();
    }

    @Test
    @DisplayName("les corrections d'un usager se relisent dans l'ordre; une fiche corrective ne corrige qu'une fois")
    default void correctionsParFiche() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        UUID originale = fiche(ici, usager, "BRADEN", 0);
        UUID corrective = fiche(ici, usager, "BRADEN", 10);
        UUID seconde = fiche(ici, usager, "BRADEN", 20);
        CorrectionDeFiche tardive = new CorrectionDeFiche(UUID.randomUUID(), ici, usager, corrective, seconde, null,
                AUTEUR, a(25));
        CorrectionDeFiche premiere = new CorrectionDeFiche(UUID.randomUUID(), ici, usager, originale, corrective,
                "Poids mal reporté", AUTEUR, a(15));
        corrections().consigner(tardive);
        corrections().consigner(premiere);

        assertThat(corrections().correctionsDe(dans(ici), usager)).containsExactly(premiere, tardive);
        assertThat(corrections().correctionsDe(dans(ici), new IdentifiantUsager(UUID.randomUUID()))).isEmpty();
        assertThatThrownBy(() -> corrections().consigner(new CorrectionDeFiche(UUID.randomUUID(), ici, usager,
                originale, seconde, null, AUTEUR, a(30)))).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("mes brouillons : une saisie se nomme par le titre de l'établissement, sinon le commun, sinon son code")
    default void mesBrouillonsNommesParLeurFormulaire() {
        IdentifiantEtablissement ici = etablissementNeuf();
        UUID nord = UUID.randomUUID();
        String propre = "P" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String commun = "C" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String sansVersion = "S" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        versionDeFormulaire(propre, 1, "Titre commun", null);
        versionDeFormulaire(propre, 1, "Titre de l'établissement", ici);
        versionDeFormulaire(commun, 1, "Échelle commune", null);
        IdentifiantUsager suivi = usagerAuRegistre(ici, "Paul", "Gagnon");
        IdentifiantUsager horsEquipe = usagerAuRegistre(ici, "Rose", "Tremblay");
        episode(ici, suivi, nord, "SUSPENDU");
        SaisieEnCours sienne = ouverte(ici, suivi, propre, 30);
        SaisieEnCours commune = ouverte(ici, horsEquipe, commun, 20);
        SaisieEnCours anonyme = ouverte(ici, suivi, sansVersion, 10);
        saisies().enregistrer(saisie(ici, suivi, propre, 40, StatutDeSaisie.ABANDONNEE, null));
        ouverte(ici, new IdentifiantUsager(UUID.randomUUID()), propre, 50);

        assertThat(mesBrouillons().formulairesEnCours(par(AUTEUR, ici), PorteeDeLecture.toutLEtablissement(), 10))
                .containsExactly(enCours(sienne, "Paul Gagnon", "Titre de l'établissement"),
                        enCours(commune, "Rose Tremblay", "Échelle commune"),
                        enCours(anonyme, "Paul Gagnon", sansVersion));
        assertThat(mesBrouillons().formulairesEnCours(par(AUTEUR, ici),
                PorteeDeLecture.equipes(Set.of(new IdentifiantEquipe(nord))), 10))
                .extracting(BrouillonATerminer::identifiant)
                .containsExactly(sienne.identifiant(), anonyme.identifiant());
        assertThat(mesBrouillons().formulairesEnCours(par("inf.allard", ici), PorteeDeLecture.toutLEtablissement(),
                10)).isEmpty();
    }

    private static BrouillonATerminer enCours(SaisieEnCours saisie, String nom, String libelle) {
        return new BrouillonATerminer(saisie.identifiant(), BrouillonATerminer.Nature.FORMULAIRE, saisie.usager(), nom,
                libelle, saisie.modifieeA());
    }

    @Test
    @DisplayName("un autre établissement ne voit ni saisie, ni retrait, ni correction")
    default void rienNeFranchitLEtablissement() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        IdentifiantUsager usager = usagerAuRegistre(ici, "Paul", "Gagnon");
        SaisieEnCours saisie = ouverte(ici, usager, "BRADEN", 10);
        retraits().consigner(new RetraitDeVersion("BRADEN", 1, ici, a(5), a(4), "pilote", "Périmé"));
        corrections().consigner(new CorrectionDeFiche(UUID.randomUUID(), ici, usager, fiche(ici, usager, "BRADEN", 0),
                fiche(ici, usager, "BRADEN", 10), null, AUTEUR, a(15)));

        assertThat(saisies().parIdentifiant(dans(ailleurs), saisie.identifiant())).isEmpty();
        assertThat(saisies().deLUsager(dans(ailleurs), usager, 5)).isEmpty();
        assertThat(retraits().retraits(dans(ailleurs), "BRADEN")).isEmpty();
        assertThat(corrections().correctionsDe(dans(ailleurs), usager)).isEmpty();
        assertThat(mesBrouillons().formulairesEnCours(par(AUTEUR, ailleurs), PorteeDeLecture.toutLEtablissement(),
                10)).isEmpty();
    }
}
