package ca.vinaitsolution.telesoin.application.libelle;

import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.DepotPreferencesDeLangue;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.LibelleInvalide;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.util.List;
import java.util.Optional;

/**
 * Critère 1.2 (ADR-0120) — la langue de l'interface retenue au profil de la personne connectée.
 *
 * <p>Retenue au profil plutôt que dans le navigateur, elle suit la personne d'un poste à l'autre. Elle prime
 * sur la langue que demande le navigateur; à défaut de l'une et de l'autre, le français, langue de la
 * plateforme (Contrat 10.03). Chacun ne lit et n'écrit que la sienne : aucune permission n'est exigée au-delà
 * d'une session, et l'identité vient toujours du contexte, jamais de la demande.
 */
public class ChoisirLaLangueDuProfil {

    private final CatalogueDesLibelles catalogue;
    private final DepotPreferencesDeLangue depot;

    public ChoisirLaLangueDuProfil(CatalogueDesLibelles catalogue, DepotPreferencesDeLangue depot) {
        this.catalogue = catalogue;
        this.depot = depot;
    }

    /**
     * La langue retenue au profil ({@code null} si aucune) et les langues offertes.
     *
     * @param langue   code de la langue retenue, absent si la personne n'en a choisi aucune
     * @param offertes codes des langues livrées, dans l'ordre alphabétique
     */
    public record VueLangueDuProfil(String langue, List<String> offertes) {
    }

    public VueLangueDuProfil lire(ContexteAutorisation contexte) {
        return vue(preferee(contexte));
    }

    /** Retient la langue choisie, si elle est livrée; sinon, refus et rien n'est écrit. */
    public VueLangueDuProfil choisir(ContexteAutorisation contexte, String code) {
        LangueDeLibelle langue = new LangueDeLibelle(code);
        if (!catalogue.langues().contains(langue)) {
            throw new LibelleInvalide("refus.application.libelle.langue-offerte-interface",
                    "La langue « {{langue}} » n'est pas offerte par l'interface.",
                    ParametreDeRefus.texte("langue", String.valueOf(langue)));
        }
        depot.retenir(contexte.etablissement(), contexte.identifiantUtilisateur(), langue);
        return vue(Optional.of(langue));
    }

    /**
     * La langue dans laquelle servir la personne : la sienne si elle en a retenu une, sinon celle du navigateur
     * si elle est livrée, sinon le français.
     *
     * @param etiquette langue demandée par le navigateur ({@code Accept-Language}), éventuellement absente
     */
    public LangueDeLibelle langueEffective(ContexteAutorisation contexte, String etiquette) {
        return preferee(contexte).orElseGet(() -> {
            LangueDeLibelle demandee = LangueDeLibelle.depuisEtiquette(etiquette);
            return catalogue.langues().contains(demandee) ? demandee : LangueDeLibelle.FRANCAIS;
        });
    }

    private Optional<LangueDeLibelle> preferee(ContexteAutorisation contexte) {
        return depot.preferee(contexte.etablissement(), contexte.identifiantUtilisateur())
                .filter(catalogue.langues()::contains);
    }

    private VueLangueDuProfil vue(Optional<LangueDeLibelle> langue) {
        return new VueLangueDuProfil(langue.map(LangueDeLibelle::code).orElse(null),
                catalogue.langues().stream().map(LangueDeLibelle::code).toList());
    }
}
