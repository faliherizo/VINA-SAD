package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;
import java.util.UUID;

/**
 * Le dossier d'un usager archivé — conservation semi-active (Devis 16.19, ADR-0092) : désormais en lecture
 * seule, retiré des listes courantes, relisible par son paquet scellé.
 *
 * <p>Inscrit en ajout seul : l'archivage ne se défait pas. Seule la destruction du dossier, par le moteur de
 * destruction, l'efface avec lui.
 *
 * @param consignation l'archivage : son identifiant (celui du paquet), l'établissement, qui l'a approuvé, quand
 * @param proposition  la proposition d'épuration approuvée qui l'a ordonné
 * @param rang         le rang de l'élément dans cette proposition
 * @param conditions   durée de conservation et lieu de l'archive (ADR-0138); absentes pour une archive scellée
 *                     avant que l'établissement ne les règle
 */
public record DossierArchive(Consignation consignation, UUID usager, UUID proposition, int rang,
                             PaquetScelle paquet, Optional<ConditionsDeLArchive> conditions) {

    /** Une archive scellée sans conditions déclarées (avant ADR-0138). */
    public DossierArchive(Consignation consignation, UUID usager, UUID proposition, int rang, PaquetScelle paquet) {
        this(consignation, usager, proposition, rang, paquet, Optional.empty());
    }

    public DossierArchive {
        if (consignation == null || usager == null || proposition == null || paquet == null || conditions == null) {
            throw new RegleMetierViolee("refus.domaine.conservation.dossier-archive-nomme-usager-epuration-qui-ordonne",
                    "Un dossier archivé nomme son usager, l'épuration qui l'a ordonné et son "
                    + "paquet.");
        }
        if (rang < 1) {
            throw new RegleMetierViolee("refus.domaine.conservation.rang-element-epuration-commence-1",
                    "Le rang d'un élément d'épuration commence à 1.");
        }
        if (!paquet.identifiant().equals(consignation.identifiant())) {
            throw new RegleMetierViolee("refus.domaine.conservation.archivage-porte-identifiant-paquet",
                    "L'archivage porte l'identifiant de son paquet.");
        }
    }
}
