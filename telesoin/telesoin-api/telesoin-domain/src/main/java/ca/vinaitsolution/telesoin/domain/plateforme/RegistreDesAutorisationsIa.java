package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Registre des autorisations d'utiliser l'IA d'un établissement (Contrat 10.26, ADR-0016).
 *
 * <p><strong>Règle de continuité.</strong> Les établissements inscrits avant ce registre ont le
 * module d'IA actif (migration 035) sans qu'aucune autorisation n'ait été saisie : en inventer une
 * serait faux, couper l'usage du jour au lendemain romprait un service sans que l'organisme l'ait
 * demandé. Tant que leur registre est <em>vide</em>, l'usage se poursuit et est signalé
 * ({@link SituationDeLIa#ACTIVE_SANS_AUTORISATION_ENREGISTREE}); une nouvelle activation, elle, exige
 * une autorisation. Dès la première inscription, le registre gouverne seul : expiration ou retrait
 * font cesser l'usage.
 */
public final class RegistreDesAutorisationsIa {

    private final IdentifiantEtablissement etablissement;
    private final List<AutorisationIa> autorisations;

    public RegistreDesAutorisationsIa(IdentifiantEtablissement etablissement, List<AutorisationIa> autorisations) {
        if (etablissement == null) {
            throw new AutorisationIaInvalide("refus.domaine.plateforme.registre-autorisations-celui-etablissement",
                    "Un registre d'autorisations est celui d'un établissement.");
        }
        this.etablissement = etablissement;
        this.autorisations = (autorisations == null ? List.<AutorisationIa>of() : autorisations).stream()
                .sorted(Comparator.comparing((AutorisationIa autorisation) -> autorisation.inscription().a())
                        .reversed())
                .toList();
    }

    public static RegistreDesAutorisationsIa vide(IdentifiantEtablissement etablissement) {
        return new RegistreDesAutorisationsIa(etablissement, List.of());
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    /** Les autorisations, de la plus récemment inscrite à la plus ancienne. */
    public List<AutorisationIa> autorisations() {
        return autorisations;
    }

    public boolean estVide() {
        return autorisations.isEmpty();
    }

    /** L'autorisation en vigueur ce jour-là; s'il y en a plusieurs, celle dont la validité commence le plus tard. */
    public Optional<AutorisationIa> enVigueurLe(LocalDate jour) {
        return autorisations.stream()
                .filter(autorisation -> autorisation.estEnVigueurLe(jour))
                .max(Comparator.comparing(autorisation -> autorisation.termes().periode().du()));
    }

    /** Un module soumis à l'autorisation peut-il servir ce jour-là ? Voir la règle de continuité. */
    public boolean permetLUsageLe(LocalDate jour) {
        return estVide() || enVigueurLe(jour).isPresent();
    }

    /** @throws AutorisationIaRequise si aucune autorisation n'est en vigueur à cette date */
    public void exigerEnVigueurLe(LocalDate jour) {
        if (enVigueurLe(jour).isEmpty()) {
            throw new AutorisationIaRequise("refus.domaine.plateforme.autorisation-ecrite-organisme-utiliser-ia-vigueur-contrat",
                    "Aucune autorisation écrite de l'organisme d'utiliser l'IA n'est en vigueur au {{jour}} "
                    + "pour « {{etablissement}} » (Contrat 10.26) : inscrivez-la au registre d'abord.",
                    ParametreDeRefus.texte("jour", String.valueOf(jour)),
                    ParametreDeRefus.texte("etablissement", String.valueOf(etablissement)));
        }
    }

    public AutorisationIa autorisation(UUID identifiant) {
        return autorisations.stream()
                .filter(autorisation -> autorisation.identifiant().equals(identifiant))
                .findFirst()
                .orElseThrow(() -> new RessourceIntrouvable("refus.domaine.plateforme.aucune-autorisation-registre",
                        "Aucune autorisation « {{identifiant}} » au registre de « {{etablissement}} ».",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)),
                        ParametreDeRefus.texte("etablissement", String.valueOf(etablissement))));
    }

    /**
     * Exige une autorisation en vigueur pour un usage d'IA qu'aucun module soumis ne porte — l'aide à
     * l'interprétation quand un modèle la rédige (ADR-0020).
     *
     * <p>Sans règle de continuité : celle-ci ne vaut que pour un module d'IA activé avant le registre
     * (migration 035). Un tel usage n'a jamais été activé par personne; le laisser servir sur un registre
     * vide reviendrait à présumer une autorisation.
     *
     * @param usage ce qui est refusé, dit à la personne qui le demande
     * @throws AutorisationIaRequise avec la raison : jamais inscrite, retirée, expirée ou pas encore en vigueur
     */
    public void exigerPourLUsageLe(LocalDate jour, String usage) {
        Optional<String> empechement = empechementLe(jour);
        if (empechement.isPresent()) {
            throw new AutorisationIaRequise("refus.domaine.plateforme.contrat-10-26",
                    "{{usage}} : {{empechement}} (Contrat 10.26).",
                    ParametreDeRefus.texte("usage", String.valueOf(usage)),
                    ParametreDeRefus.texte("empechement", String.valueOf(empechement.get())));
        }
    }

    /**
     * Pourquoi aucune autorisation n'est en vigueur ce jour-là; vide si l'une l'est.
     *
     * <p>La raison se lit sur la dernière autorisation inscrite : c'est elle que l'établissement
     * reconnaîtra (« celle de mars a été retirée »), non la plus ancienne.
     */
    public Optional<String> empechementLe(LocalDate jour) {
        if (enVigueurLe(jour).isPresent()) {
            return Optional.empty();
        }
        if (estVide()) {
            return Optional.of("aucune autorisation écrite de l'organisme n'est inscrite au registre");
        }
        AutorisationIa derniere = autorisations.getFirst();
        String reference = derniere.termes().ecrit().reference();
        EtatDeLAutorisationIa etat = derniere.etatLe(jour);
        if (etat == EtatDeLAutorisationIa.RETIREE) {
            return Optional.of("l'autorisation « %s » a été retirée".formatted(reference));
        }
        if (etat == EtatDeLAutorisationIa.A_VENIR) {
            return Optional.of("l'autorisation « %s » n'entre en vigueur que le %s"
                    .formatted(reference, derniere.termes().periode().du()));
        }
        // Seule reste l'expiration : une période ouverte n'expire jamais, la fin est donc présente.
        return Optional.of("l'autorisation « %s » a expiré le %s"
                .formatted(reference, derniere.termes().periode().au()));
    }

    /** @param moduleActive un module soumis à l'autorisation est activé ce jour-là, autorisé ou non */
    public SituationDeLIa situationLe(LocalDate jour, boolean moduleActive) {
        if (enVigueurLe(jour).isPresent()) {
            return SituationDeLIa.AUTORISEE;
        }
        if (!moduleActive) {
            return SituationDeLIa.NON_AUTORISEE;
        }
        return estVide() ? SituationDeLIa.ACTIVE_SANS_AUTORISATION_ENREGISTREE : SituationDeLIa.SUSPENDUE;
    }
}
