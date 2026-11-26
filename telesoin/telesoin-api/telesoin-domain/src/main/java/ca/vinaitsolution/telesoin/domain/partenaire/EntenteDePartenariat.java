package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Entente de base avec un partenaire (critère 8.3, ADR-0047) : sa référence, les services qu'elle couvre et
 * sa période. Elle borne ce que l'établissement peut confier au partenaire : une demande ne s'oriente vers lui
 * que pour un service qu'une entente en vigueur couvre. Immuable une fois inscrite; une entente révisée en
 * est une nouvelle. Ni tarif ni unité : la tarification (critère 9.x) n'est pas modélisée.
 *
 * @param fin dernier jour de l'entente, s'il est connu
 */
public record EntenteDePartenariat(UUID identifiant, UUID partenaire, IdentifiantEtablissement etablissement,
                                   String reference, Set<IdentifiantValeur> services, LocalDate debut,
                                   Optional<LocalDate> fin, String inscritePar, Instant inscriteLe) {

    static final int REFERENCE_MAXIMALE = 100;

    public EntenteDePartenariat {
        Objects.requireNonNull(identifiant, "identifiant");
        Objects.requireNonNull(partenaire, "partenaire");
        Objects.requireNonNull(etablissement, "etablissement");
        reference = Coordonnees.nettoyer(reference, REFERENCE_MAXIMALE, "La référence de l'entente");
        services = services == null ? Set.of() : Set.copyOf(services);
        fin = fin == null ? Optional.empty() : fin;
        if (reference == null || debut == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.entente-reference-date-debut",
                    "Une entente a une référence et une date de début.");
        }
        if (services.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.entente-couvre-moins-service",
                    "Une entente couvre au moins un service.");
        }
        if (fin.filter(dernierJour -> dernierJour.isBefore(debut)).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.entente-finit-avant-avoir-commence",
                    "Une entente ne finit pas avant d'avoir commencé.");
        }
        if (inscritePar == null || inscritePar.isBlank() || inscriteLe == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.entente-imputable-datee",
                    "Une entente est imputable et datée.");
        }
    }

    /** Vrai si l'entente est en vigueur ce jour-là, du premier au dernier jour compris. */
    public boolean estEnVigueurLe(LocalDate jour) {
        return !jour.isBefore(debut) && fin.filter(jour::isAfter).isEmpty();
    }

    /** Vrai si l'entente couvre ce service ce jour-là. */
    public boolean couvre(IdentifiantValeur service, LocalDate jour) {
        return estEnVigueurLe(jour) && services.contains(service);
    }

    /** Une entente ne couvre que des services que le partenaire offre. */
    public void exigerOfferts(FicheDuPartenaire fiche) {
        if (!fiche.services().containsAll(services)) {
            throw new RegleMetierViolee("refus.domaine.partenaire.entente-couvre-services-partenaire-offre",
                    "Une entente ne couvre que des services que le partenaire offre.");
        }
    }
}
