package ca.vinaitsolution.telesoin.application.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.FormatsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PartenairesEnMemoire;
import ca.vinaitsolution.telesoin.application.facturation.GererLesFormatsDeFacture.CommandeEssai;
import ca.vinaitsolution.telesoin.application.facturation.GererLesFormatsDeFacture.CommandeFormat;
import ca.vinaitsolution.telesoin.application.facturation.GererLesFormatsDeFacture.VueEssai;
import ca.vinaitsolution.telesoin.application.facturation.GererLesFormatsDeFacture.VueFormats;
import ca.vinaitsolution.telesoin.application.facturation.GererLesFormatsDeFacture.VueVersion;
import ca.vinaitsolution.telesoin.domain.facturation.ChampDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.DescriptionDeFormat;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.Coordonnees;
import ca.vinaitsolution.telesoin.domain.partenaire.FicheDuPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Responsable;
import ca.vinaitsolution.telesoin.domain.partenaire.StatutDuPartenaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Décrire, essayer à blanc, mettre en vigueur et rétablir un format d'import (critère 9.1, ADR-0110). */
@DisplayName("Formats d'import des factures (ADR-0110)")
class GererLesFormatsDeFactureTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-10T15:00:00Z");
    private static final ContexteAutorisation PILOTE = new ContexteAutorisation("pil.roy", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE));
    private static final ContexteAutorisation INTERVENANTE = new ContexteAutorisation("inf", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_INTERVENANT));
    private static final SaisieDeFormat TFP1 = SaisieDeFormat.de(DescriptionDeFormat.tfp1());

    private final UUID eesad = UUID.randomUUID();
    private final FormatsEnMemoire depot = new FormatsEnMemoire();
    private final PartenairesEnMemoire.Partenaires partenaires = new PartenairesEnMemoire.Partenaires();
    private final GererLesFormatsDeFacture gerer = new GererLesFormatsDeFacture(
            new GererLesFormatsDeFacture.Registres(depot, partenaires, contexte -> Set.of("AIDE")),
            Clock.fixed(MAINTENANT, ZoneOffset.UTC), UUID::randomUUID);

    @BeforeEach
    void preparer() {
        Coordonnees coordonnees = new Coordonnees("12, rue de la Mer", "418-555-0101", "aide@eesad.ca");
        partenaires.inscrire(Partenaire.inscrire(eesad, ICI, new FicheDuPartenaire("EÉSAD de la Côte",
                new IdentifiantValeur(UUID.randomUUID()), coordonnees, Set.of("gaspe"),
                Set.of(new IdentifiantValeur(UUID.randomUUID())), Optional.empty(),
                List.of(new Responsable("Julie Cyr", "Directrice", coordonnees)), StatutDuPartenaire.ACTIF, null),
                "pil", MAINTENANT));
    }

    private static byte[] fichier(String lignes) {
        return ("nam;date;service;quantite;montant\n" + lignes).getBytes(StandardCharsets.UTF_8);
    }

    private UUID version(UUID prestataire) {
        return UUID.fromString(gerer.enregistrer(PILOTE, new CommandeFormat(prestataire, "Réel", TFP1)).identifiant());
    }

    @Test
    @DisplayName("une version se numérote par portée, s'essaie, s'active, puis se quitte; l'historique garde tout")
    void cycle() {
        assertThat(gerer.formats(PILOTE).livre()).isEqualTo(TFP1);
        UUID premiere = version(eesad);
        VueVersion seconde = gerer.enregistrer(PILOTE, new CommandeFormat(eesad, "Réel", TFP1));
        assertThat(seconde.numero()).isEqualTo(2);
        assertThat(seconde.essayee()).isFalse();
        assertThat(seconde.creePar()).isEqualTo("pil.roy");
        VueEssai essai = gerer.essayer(PILOTE, premiere, new CommandeEssai(null,
                fichier("TREL48531216;2027-03-02;AIDE;1,5;52,50\nTREL48531216;2027-03-02;REPAS;1;9\n")));
        assertThat(essai.reussi()).isTrue();
        assertThat(essai.lignesLues()).isEqualTo(2);
        assertThat(essai.montantEnCents()).isEqualTo(6_150);
        assertThat(essai.servicesInconnus()).containsExactly("REPAS");
        assertThat(essai.apercu().getFirst()).isEqualTo(new GererLesFormatsDeFacture.VueLigneEssayee(2,
                "TREL48531216", "2027-03-02", "AIDE", "1.5", 5_250));
        VueFormats actif = gerer.activer(PILOTE, premiere, "Fichier reçu de l'EÉSAD");
        assertThat(actif.versions()).extracting(VueVersion::enVigueur).containsExactly(false, true);
        assertThat(actif.versions().getLast().prestataire()).isEqualTo(eesad.toString());
        VueFormats rendu = gerer.retablir(PILOTE, eesad, "Retour");
        assertThat(rendu.historique()).extracting(GererLesFormatsDeFacture.VueChangement::numero)
                .containsExactly(null, 1);
        assertThat(rendu.historique().getLast().nom()).isEqualTo("Réel");
        assertThat(rendu.versions()).noneMatch(VueVersion::enVigueur);
    }

    @Test
    @DisplayName("un essai en échec dit les lignes fautives, sans ouvrir l'activation")
    void essaiEnEchec() {
        UUID pourTous = version(null);
        VueEssai essai = gerer.essayer(PILOTE, pourTous, new CommandeEssai(eesad, fichier("TREL48531216;hier;A;1;1\n")));
        assertThat(essai.reussi()).isFalse();
        assertThat(essai.erreurs()).containsExactly("Ligne 2 : date illisible (AAAA-MM-JJ attendu).");
        assertThat(gerer.essayer(PILOTE, pourTous, new CommandeEssai(eesad, null)).reussi()).isFalse();
        assertThatThrownBy(() -> gerer.activer(PILOTE, pourTous, "m")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> gerer.essayer(PILOTE, pourTous, new CommandeEssai(null, fichier(""))))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("prestataire");
        assertThatThrownBy(() -> gerer.essayer(PILOTE, pourTous, new CommandeEssai(UUID.randomUUID(), fichier(""))))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> gerer.retablir(PILOTE, null, "m")).isInstanceOf(RegleMetierViolee.class);
        gerer.essayer(PILOTE, pourTous, new CommandeEssai(eesad, fichier("TREL48531216;2027-03-02;AIDE;1;35\n")));
        assertThat(gerer.activer(PILOTE, pourTous, "m").historique().getFirst().prestataire()).isNull();
    }

    @Test
    @DisplayName("refus : description absente, ambiguë, partenaire inconnu")
    void descriptionsRefusees() {
        assertThatThrownBy(() -> gerer.enregistrer(PILOTE, new CommandeFormat(null, "x", null)))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> version(UUID.randomUUID())).isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> avec(null, Map.of()).description()).isInstanceOf(RegleMetierViolee.class);
        SaisieDeFormat.Colonne nam = new SaisieDeFormat.Colonne(ChampDeFacture.NAM, "nam", null);
        assertThatThrownBy(() -> avec(List.of(nam, nam), Map.of()).description())
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("une seule colonne");
        assertThatThrownBy(() -> avec(List.of(new SaisieDeFormat.Colonne(null, "nam", null)), Map.of()).description())
                .isInstanceOf(RegleMetierViolee.class);
        List<SaisieDeFormat.Colonne> avecPrestataire = new ArrayList<>(TFP1.colonnes());
        avecPrestataire.add(new SaisieDeFormat.Colonne(ChampDeFacture.PRESTATAIRE, "presta", null));
        assertThatThrownBy(() -> gerer.enregistrer(PILOTE, new CommandeFormat(null, "x", avec(avecPrestataire,
                Map.of("E-1", UUID.randomUUID()))))).isInstanceOf(RessourceIntrouvable.class);
        assertThat(gerer.enregistrer(PILOTE, new CommandeFormat(null, "x", avec(avecPrestataire,
                Map.of("E-1", eesad)))).description().prestataires()).containsEntry("E-1", eesad);
    }

    private static SaisieDeFormat avec(List<SaisieDeFormat.Colonne> colonnes, Map<String, UUID> prestataires) {
        return new SaisieDeFormat(TFP1.encodage(), TFP1.separateur(), TFP1.guillemets(), TFP1.entete(),
                TFP1.ignoreesDebut(), TFP1.ignoreesFin(), TFP1.ignoreesPrefixe(), colonnes, TFP1.date(),
                TFP1.decimale(), TFP1.milliers(), TFP1.dollarTolere(), TFP1.montant(), TFP1.quantite(), TFP1.unites(),
                TFP1.services(), prestataires);
    }

    @Test
    @DisplayName("refus par défaut : chaque geste exige la permission")
    void refusParDefaut() {
        UUID version = version(eesad);
        assertThatThrownBy(() -> gerer.formats(INTERVENANTE)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.enregistrer(INTERVENANTE, new CommandeFormat(eesad, "x", TFP1)))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.essayer(INTERVENANTE, version, new CommandeEssai(eesad, fichier(""))))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.activer(INTERVENANTE, version, "m")).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.retablir(INTERVENANTE, eesad, "m")).isInstanceOf(AccesRefuse.class);
    }
}
