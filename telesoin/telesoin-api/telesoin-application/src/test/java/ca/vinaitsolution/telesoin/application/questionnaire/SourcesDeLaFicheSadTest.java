package ca.vinaitsolution.telesoin.application.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.AdresseDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.PersonneRessource;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** La fiche SAD préremplit les formulaires (critère 4.4, US-614, ADR-0217). */
@DisplayName("Sources de la fiche SAD (US-614)")
class SourcesDeLaFicheSadTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ContexteAutorisation INF = new ContexteAutorisation("inf.roy", ICI, Set.of(),
            Set.of(Role.ROLE_TS_INTERVENANT));
    private static final Instant REVISEE = Instant.parse("2026-12-01T15:00:00Z");
    private static final Instant MAINTENANT = Instant.parse("2026-12-11T15:00:00Z");
    private static final Set<String> TOUTES = Set.of(SourcesDeLaFicheSad.LANGUE, SourcesDeLaFicheSad.LIEU_DE_PRESTATION,
            SourcesDeLaFicheSad.ADRESSES, SourcesDeLaFicheSad.PERSONNES_RESSOURCES);

    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final FicheUsagerEnMemoire.Historique historique = new FicheUsagerEnMemoire.Historique();
    private final FicheUsagerEnMemoire.Fiches fiches = new FicheUsagerEnMemoire.Fiches(new DepotsEnMemoire.Usagers(),
            historique);
    private final SourcesDeLaFicheSad sources = new SourcesDeLaFicheSad(fiches, historique, referentiels.consultation());
    private final IdentifiantUsager rita = new IdentifiantUsager(UUID.randomUUID());

    private IdentifiantValeur valeur(String type, String code) {
        return new IdentifiantValeur(referentiels.valeur(ICI, type, code));
    }

    private AdresseDeLUsager adresse(String type, String civique, boolean lieuDePrestation) {
        return new AdresseDeLUsager(valeur(ReferentielsDeLaFiche.TYPE_D_ADRESSE, type), civique, Optional.empty(),
                "Gaspé", Optional.of("QC"), Optional.of("G4X1A1"), lieuDePrestation, Optional.of("Sonner deux fois"));
    }

    private void enregistrer(ContenuDeLaFiche contenu) {
        fiches.enregistrer(FicheUsager.vierge(rita, ICI).reviser(0, contenu, id -> id.valeur().toString(), "agent",
                REVISEE).orElseThrow());
    }

    @Test
    @DisplayName("langue, lieu de prestation, adresses et personnes-ressources, en clair et datés de la révision")
    void ficheComplete() {
        enregistrer(new ContenuDeLaFiche(Optional.empty(), Optional.of(valeur(ReferentielsDeLaFiche.LANGUE, "FR")),
                Optional.empty(),
                List.of(adresse("POSTALE", "C.P. 45", false), adresse("DOMICILE", "12, rue des Érables", true)),
                List.of(new PersonneRessource("Paul Tremblay", valeur(ReferentielsDeLaFiche.LIEN_AVEC_L_USAGER, "ENFANT"),
                        valeur(ReferentielsDeLaFiche.ROLE_DE_PERSONNE_RESSOURCE, "PROCHE_AIDANT"),
                        Optional.of("418-555-0199"), Optional.empty())),
                List.of()));

        Map<String, OrigineDuPreremplissage> lues = sources.lire(INF, rita, TOUTES, MAINTENANT);

        assertThat(lues.get(SourcesDeLaFicheSad.LANGUE).valeurLue()).isEqualTo("Français");
        assertThat(lues.get(SourcesDeLaFicheSad.LIEU_DE_PRESTATION).valeurLue())
                .isEqualTo("12, rue des Érables, Gaspé (QC), G4X 1A1");
        assertThat(lues.get(SourcesDeLaFicheSad.ADRESSES).valeurLue()).isEqualTo(
                "Adresse postale : C.P. 45, Gaspé (QC), G4X 1A1 — accès : Sonner deux fois\n"
                + "Domicile : 12, rue des Érables, Gaspé (QC), G4X 1A1 — lieu de prestation — accès : Sonner deux fois");
        assertThat(lues.get(SourcesDeLaFicheSad.PERSONNES_RESSOURCES).valeurLue())
                .isEqualTo("Paul Tremblay (Enfant, Proche aidant) : 418-555-0199");
        assertThat(lues.values()).allSatisfy(lue -> assertThat(lue.dateDeLaDonnee()).isEqualTo(REVISEE));
        assertThat(lues.get(SourcesDeLaFicheSad.LANGUE).libelle()).contains("fiche SAD");
    }

    @Test
    @DisplayName("une fiche sans langue, sans adresse ni personne-ressource ne préremplit rien de cela")
    void ficheVide() {
        enregistrer(new ContenuDeLaFiche(Optional.of("D-1"), Optional.empty(), Optional.empty(), List.of(), List.of(),
                List.of()));

        assertThat(sources.lire(INF, rita, TOUTES, MAINTENANT)).isEmpty();
    }

    @Test
    @DisplayName("sans fiche, ou sans source de la famille demandée, rien n'est lu")
    void rien() {
        assertThat(sources.lire(INF, rita, TOUTES, MAINTENANT)).isEmpty();
        enregistrer(new ContenuDeLaFiche(Optional.empty(), Optional.of(valeur(ReferentielsDeLaFiche.LANGUE, "EN")),
                Optional.empty(), List.of(), List.of(), List.of()));
        assertThat(sources.lire(INF, rita, Set.of("USAGER.NOM"), MAINTENANT)).isEmpty();
        assertThat(sources.declarees()).hasSize(4);
    }

    @Test
    @DisplayName("une fiche sans historique se date de la lecture")
    void sansHistorique() {
        enregistrer(new ContenuDeLaFiche(Optional.empty(), Optional.of(valeur(ReferentielsDeLaFiche.LANGUE, "EN")),
                Optional.empty(), List.of(), List.of(), List.of()));
        historique.modifications.clear();

        assertThat(sources.lire(INF, rita, Set.of(SourcesDeLaFicheSad.LANGUE), MAINTENANT)
                .get(SourcesDeLaFicheSad.LANGUE).dateDeLaDonnee()).isEqualTo(MAINTENANT);
    }
}
