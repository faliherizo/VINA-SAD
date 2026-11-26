package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Preuve;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * L'historique du consentement d'un usager à une finalité, en ajout seul (critère 16.18 du Devis,
 * ADR-0028).
 *
 * <p>L'état se lit sur la dernière déclaration; aucune n'est jamais modifiée ni retirée. Les
 * enchaînements admis sont ceux qui ont un sens pour l'usager :
 *
 * <ul>
 *   <li>un <strong>accord</strong> se donne à tout moment — y compris après un refus ou une
 *       révocation, ou pour se prononcer sur une version nouvelle du texte —, mais pas deux fois de
 *       suite sur la même version, ce qui ne prouverait rien de plus;</li>
 *   <li>un <strong>refus</strong> se consigne tant que rien n'est accordé : un accord en vigueur se
 *       <em>révoque</em>, et le dire ainsi garde la trace de ce qui a été retiré;</li>
 *   <li>une <strong>révocation</strong> retire un accord en vigueur, et rien d'autre.</li>
 * </ul>
 */
public final class HistoriqueDuConsentement {

    private final IdentifiantEtablissement etablissement;
    private final IdentifiantUsager usager;
    private final IdentifiantValeur finalite;
    private final List<DeclarationDeConsentement> declarations;

    public HistoriqueDuConsentement(IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                                    IdentifiantValeur finalite, List<DeclarationDeConsentement> declarations) {
        this.etablissement = Objects.requireNonNull(etablissement);
        this.usager = Objects.requireNonNull(usager);
        this.finalite = Objects.requireNonNull(finalite);
        boolean etrangere = declarations.stream().anyMatch(declaration -> !declaration.etablissement().equals(etablissement)
                || !declaration.usager().equals(usager) || !declaration.finalite().equals(finalite));
        if (etrangere) {
            throw new RegleMetierViolee("refus.domaine.consentement.historique-consentement-reunit-declarations",
                    "L'historique d'un consentement ne réunit que les déclarations d'un usager, "
                    + "d'un établissement et d'une finalité.");
        }
        this.declarations = declarations.stream()
                .sorted(Comparator.comparingInt(DeclarationDeConsentement::rang)).toList();
    }

    public List<DeclarationDeConsentement> declarations() {
        return declarations;
    }

    public Optional<DeclarationDeConsentement> derniere() {
        return declarations.isEmpty() ? Optional.empty() : Optional.of(declarations.getLast());
    }

    public EtatDuConsentement etat() {
        return derniere().map(DeclarationDeConsentement::etatApres).orElse(EtatDuConsentement.NON_DECLARE);
    }

    /**
     * La déclaration suivante, si l'enchaînement est admis. Elle n'est pas ajoutée ici : le dépôt
     * l'enregistre, et son rang unique refuse une déclaration concurrente qui prétendrait au même.
     */
    public DeclarationDeConsentement declarer(UUID identifiant, Nature nature, Preuve preuve) {
        Objects.requireNonNull(nature, "La nature d'une déclaration est obligatoire.");
        Objects.requireNonNull(preuve, "La preuve d'une déclaration est obligatoire.");
        derniere().ifPresent(precedente -> {
            if (preuve.survenueA().isBefore(precedente.preuve().survenueA())) {
                throw new RegleMetierViolee("refus.domaine.consentement.declaration-peut-preceder-derniere-consignee",
                        "Une déclaration ne peut pas précéder la dernière consignée pour "
                        + "cette finalité.");
            }
        });
        exigerLEnchainement(nature, preuve);
        return new DeclarationDeConsentement(identifiant, etablissement, usager, finalite,
                declarations.size() + 1, nature, preuve);
    }

    private void exigerLEnchainement(Nature nature, Preuve preuve) {
        EtatDuConsentement etat = etat();
        boolean accorde = etat == EtatDuConsentement.ACCORDE;
        if (nature == Nature.ACCORD) {
            if (accorde && Objects.equals(derniere().orElseThrow().preuve().versionDuTexte(), preuve.versionDuTexte())) {
                throw new RegleMetierViolee("refus.domaine.consentement.usager-deja-consenti-finalite-version-texte",
                        "L'usager a déjà consenti à cette finalité sur cette version du texte.");
            }
        } else if (nature == Nature.REFUS) {
            if (accorde) {
                throw new RegleMetierViolee("refus.domaine.consentement.consentement-accorde-refuse-revoque-garde-trace",
                        "Un consentement accordé ne se refuse pas : il se révoque, ce qui "
                        + "garde la trace de ce qui est retiré.");
            }
            if (etat == EtatDuConsentement.REFUSE) {
                throw new RegleMetierViolee("refus.domaine.consentement.refus-usager-deja-consigne-finalite",
                        "Le refus de l'usager est déjà consigné pour cette finalité.");
            }
        } else if (!accorde) {
            throw new RegleMetierViolee("refus.domaine.consentement.aucun-consentement-accorde-vigueur-finalite-rien",
                    "Aucun consentement accordé n'est en vigueur pour cette finalité : "
                    + "il n'y a rien à révoquer.");
        }
    }
}
