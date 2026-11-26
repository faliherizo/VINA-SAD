package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Le tarif d'un service dans une entente avec un prestataire (critère 9.1, ADR-0067) : l'unité, le prix unitaire en
 * cents, et sa période. Immuable : un tarif révisé en est un nouveau, qui commence quand l'autre finit.
 */
public record Tarif(UUID identifiant, IdentifiantEtablissement etablissement, UUID entente, IdentifiantValeur service,
                    UniteDeTarif unite, long prixEnCents, LocalDate du, Optional<LocalDate> au, String inscritPar,
                    Instant inscritLe) {

    public Tarif {
        if (identifiant == null || etablissement == null || entente == null || service == null || unite == null
                || du == null || inscritPar == null || inscritPar.isBlank() || inscritLe == null) {
            throw new RegleMetierViolee("refus.domaine.facturation.tarif-nomme-son-entente-son-service-son-unite-sa",
                    "Un tarif nomme son entente, son service, son unité, sa période et son auteur.");
        }
        if (prixEnCents <= 0) {
            throw new RegleMetierViolee("refus.domaine.facturation.prix-unitaire-tarif-positif",
                    "Le prix unitaire d'un tarif est positif.");
        }
        au = au == null ? Optional.empty() : au;
        if (au.filter(dernier -> dernier.isBefore(du)).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.facturation.tarif-finit-avant-avoir-commence",
                    "Un tarif ne finit pas avant d'avoir commencé.");
        }
    }

    /** Vrai si le tarif vaut pour ce service ce jour-là. */
    public boolean couvre(IdentifiantValeur leService, LocalDate jour) {
        return service.equals(leService) && !jour.isBefore(du) && au.filter(jour::isAfter).isEmpty();
    }

    /**
     * Le tarif qui vaut pour ce service ce jour-là : parmi ceux qui le couvrent, le plus récemment inscrit l'emporte —
     * une grille nouvelle (US-469) remplace ainsi les tarifs plus anciens sur les jours qu'elle couvre.
     */
    public static Optional<Tarif> enVigueur(List<Tarif> tarifs, IdentifiantValeur service, LocalDate jour) {
        return tarifs.stream().filter(tarif -> tarif.couvre(service, jour))
                .max(Comparator.comparing(Tarif::inscritLe).thenComparing(Tarif::du));
    }

    /** Le montant attendu pour cette quantité, en cents, arrondi au cent. */
    public long montant(BigDecimal quantite) {
        return quantite.multiply(BigDecimal.valueOf(prixEnCents)).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }
}
