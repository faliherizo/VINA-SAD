package ca.vinaitsolution.telesoin.application.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plan.ActivationDeGabarit;
import ca.vinaitsolution.telesoin.domain.plan.ChampDuGabarit;
import ca.vinaitsolution.telesoin.domain.plan.DepotGabaritsDePlan;
import ca.vinaitsolution.telesoin.domain.plan.GabaritDePlan;
import ca.vinaitsolution.telesoin.domain.plan.NatureDeChamp;
import ca.vinaitsolution.telesoin.domain.plan.NatureDeSection;
import ca.vinaitsolution.telesoin.domain.plan.ReferenceDeGabarit;
import ca.vinaitsolution.telesoin.domain.plan.SectionDuGabarit;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link DepotGabaritsDePlan} (ADR-0142), exécuté contre chaque implémentation — en mémoire et JDBC sur
 * PostgreSQL — pour qu'elles se substituent l'une à l'autre (LSP) : ajout seul, établissement borné, une version prise
 * une seule fois, activation la plus récente faisant foi, structure relue à l'identique.
 */
public abstract class ContratDuDepotDesGabaritsDePlan {

    private static final Instant INSTANT = Instant.parse("2027-03-01T15:00:00Z");

    /** Le dépôt essayé, vide de tout gabarit pour les établissements que {@link #etablissement()} rend. */
    protected abstract DepotGabaritsDePlan depot();

    /** Un établissement neuf, où le dépôt n'a encore rien. */
    protected abstract IdentifiantEtablissement etablissement();

    /** Un type de plan de cet établissement. */
    protected abstract IdentifiantValeur typeDePlan(IdentifiantEtablissement etablissement);

    protected static GabaritDePlan gabarit(IdentifiantEtablissement etablissement, String code,
                                           Optional<GabaritDePlan> precedent) {
        SectionDuGabarit constats = new SectionDuGabarit("constats", new Libelles("Constats d'évaluation",
                "Assessment findings"), NatureDeSection.REGISTRE, true, List.of(
                new ChampDuGabarit("probleme", new Libelles("Problème ou besoin prioritaire", "Priority problem"),
                        NatureDeChamp.TEXTE, true),
                new ChampDuGabarit("heure", Libelles.francais("Heure"), NatureDeChamp.HEURE, false)),
                Optional.of(new Libelles("Résolu / satisfait", "Resolved / satisfied")));
        SectionDuGabarit elements = new SectionDuGabarit("besoins", Libelles.francais("Besoins"),
                NatureDeSection.ELEMENTS, false, List.of(new ChampDuGabarit("echeance", Libelles.francais("Échéance"),
                NatureDeChamp.DATE, true)), Optional.empty());
        return GabaritDePlan.definir(UUID.randomUUID(), etablissement, code, new GabaritDePlan.Definition(
                        new GabaritDePlan.Presentation(new Libelles("PTI", "TNP"), Optional.of("Structure publique"),
                                true), List.of(constats, elements)), precedent,
                new SignatureDeVersion("pilote", INSTANT));
    }

    @Test
    @DisplayName("une version se relit à l'identique, la plus récente fait foi, l'établissement est borné")
    void versions() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantEtablissement ailleurs = etablissement();
        GabaritDePlan premiere = gabarit(ici, "pti", Optional.empty());
        depot().definir(premiere);
        GabaritDePlan seconde = gabarit(ici, "pti", Optional.of(premiere));
        depot().definir(seconde);
        GabaritDePlan pii = gabarit(ici, "pii", Optional.empty());
        depot().definir(pii);
        depot().definir(gabarit(ailleurs, "pti", Optional.empty()));

        assertThat(depot().versions(ici)).containsExactly(pii, premiere, seconde);
        assertThat(depot().enVigueur(ici, "pti")).contains(seconde);
        assertThat(depot().enVigueur(ici, "psi")).isEmpty();
        assertThat(depot().version(ici, new ReferenceDeGabarit("pti", 1))).contains(premiere);
        assertThat(depot().version(ici, new ReferenceDeGabarit("pti", 3))).isEmpty();
        assertThat(depot().versions(ailleurs)).hasSize(1);
    }

    @Test
    @DisplayName("deux imports qui prétendent à la même version ne passent pas tous deux")
    void versionPriseUneFois() {
        IdentifiantEtablissement ici = etablissement();
        depot().definir(gabarit(ici, "pti", Optional.empty()));
        assertThatThrownBy(() -> depot().definir(gabarit(ici, "pti", Optional.empty())))
                .isInstanceOf(RegleMetierViolee.class);
        assertThat(depot().versions(ici)).hasSize(1);
    }

    @Test
    @DisplayName("l'activation la plus récente de chaque type fait foi; sans gabarit, le type est libre")
    void activations() {
        IdentifiantEtablissement ici = etablissement();
        IdentifiantValeur type = typeDePlan(ici);
        GabaritDePlan premiere = gabarit(ici, "pti", Optional.empty());
        depot().definir(premiere);
        GabaritDePlan seconde = gabarit(ici, "pti", Optional.of(premiere));
        depot().definir(seconde);
        assertThat(depot().applicable(ici, type)).isEmpty();
        assertThat(depot().activations(ici)).isEmpty();

        SignatureDeVersion pilote = new SignatureDeVersion("pilote", INSTANT);
        depot().activer(new ActivationDeGabarit(ici, type, Optional.of(premiere.reference()), pilote));
        depot().activer(new ActivationDeGabarit(ici, type, Optional.of(seconde.reference()),
                new SignatureDeVersion("pilote", INSTANT.plusSeconds(60))));
        assertThat(depot().applicable(ici, type)).contains(seconde);
        assertThat(depot().activations(ici)).singleElement().satisfies(activation -> {
            assertThat(activation.gabarit()).contains(seconde.reference());
            assertThat(activation.definition().le()).isEqualTo(INSTANT.plusSeconds(60));
        });
        assertThat(depot().applicable(etablissement(), type)).isEmpty();

        depot().activer(new ActivationDeGabarit(ici, type, Optional.empty(), pilote));
        assertThat(depot().applicable(ici, type)).isEmpty();
        assertThat(depot().activations(ici)).singleElement().satisfies(activation ->
                assertThat(activation.estActive()).isFalse());
    }
}
