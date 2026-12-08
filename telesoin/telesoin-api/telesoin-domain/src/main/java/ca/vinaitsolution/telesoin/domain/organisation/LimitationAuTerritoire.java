package ca.vinaitsolution.telesoin.domain.organisation;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import java.util.Optional;
import java.util.Set;

/**
 * Accès au dossier limité au territoire, en plus de l'équipe (critères 1.3 et 18.8 du Devis, QR-06,
 * US-600, ADR-0197).
 *
 * <p>Un réglage de l'établissement, éteint par défaut : éteint, le territoire reste un axe de
 * répartition et n'ouvre ni ne ferme rien (AD-05). Allumé, une personne qui ne lit le dossier qu'au
 * titre de ses équipes ne le lit plus que si l'usager réside dans l'un de ses territoires — celui de
 * son port d'attache et ceux des points de service de ses équipes actives.
 *
 * <p>Deux cas limites, tranchés dans le sens du moindre privilège sans priver un usager de soins :
 *
 * <ul>
 *   <li>l'<strong>usager sans territoire</strong> reste lisible par son équipe : les usagers inscrits
 *       avant le rattachement n'en ont pas, et le leur refuser fermerait leur dossier à l'équipe même
 *       qui les suit (RattachementDeLUsager);</li>
 *   <li>l'<strong>intervenant sans territoire</strong> — ni port d'attache ni équipe située — ne lit
 *       plus aucun dossier rattaché : le refus est la règle quand rien ne situe la personne, et le
 *       message dit à l'administration quoi corriger.</li>
 * </ul>
 */
public record LimitationAuTerritoire(boolean active) {

    public static final LimitationAuTerritoire ETEINTE = new LimitationAuTerritoire(false);

    /** Vrai si la limitation laisse lire ce dossier — la même décision que {@link #exiger}, sans refus. */
    public boolean admet(Set<String> territoiresDeLIntervenant, Optional<String> territoireDeLUsager) {
        return !active || territoireDeLUsager.isEmpty()
                || territoiresDeLIntervenant.contains(territoireDeLUsager.get());
    }

    public void exiger(Set<String> territoiresDeLIntervenant, Optional<String> territoireDeLUsager) {
        if (admet(territoiresDeLIntervenant, territoireDeLUsager)) {
            return;
        }
        if (territoiresDeLIntervenant.isEmpty()) {
            throw new AccesRefuse("refus.domaine.organisation.aucun-territoire-ne-vous-situe",
                    "L'accès au dossier est limité au territoire et aucun territoire ne vous situe : "
                    + "ni port d'attache, ni équipe rattachée à un point de service. Demandez à "
                    + "l'administration de vous en attribuer un.");
        }
        throw new AccesRefuse("refus.domaine.organisation.usager-reside-hors-de-vos-territoires",
                "L'accès au dossier est limité au territoire : cet usager réside hors de vos territoires.");
    }
}
