package ca.vinaitsolution.telesoin.domain.organisation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Équipe clinique responsable d'un ensemble d'épisodes de suivi (section 8 et 10.1 de l'avis).
 *
 * <p>Une équipe est rattachée à un point de service et porte ses membres. Elle sert deux usages qu'il
 * faut distinguer :
 *
 * <ul>
 *   <li>l'<strong>attribution</strong> — un épisode a une équipe responsable, ce qui rend l'alerte
 *       imputable à quelqu'un plutôt qu'à personne ;</li>
 *   <li>le <strong>filtrage par défaut</strong> — un intervenant voit d'abord les usagers de ses
 *       équipes, sans que cela lui interdise d'ouvrir les autres. Le droit vient du rôle ; l'équipe
 *       règle seulement ce qui s'affiche en premier.</li>
 * </ul>
 *
 * <p>Une équipe sans membre est refusée : elle produirait des épisodes attribués à une équipe que
 * personne ne consulte, et donc des alertes que personne ne prend en charge.
 */
public final class Equipe {

    private final IdentifiantEquipe identifiant;
    private final IdentifiantEtablissement etablissement;
    private final String codePointDeService;
    private String libelle;
    private final Set<String> membres;
    private boolean active;

    private Equipe(IdentifiantEquipe identifiant, IdentifiantEtablissement etablissement,
                   String codePointDeService, String libelle, Set<String> membres, boolean active) {
        this.identifiant = identifiant;
        this.etablissement = etablissement;
        this.codePointDeService = codePointDeService;
        this.libelle = libelle;
        this.membres = new LinkedHashSet<>(membres);
        this.active = active;
    }

    public static Equipe constituer(IdentifiantEquipe identifiant,
                                    IdentifiantEtablissement etablissement,
                                    String codePointDeService, String libelle,
                                    Set<String> membres) {
        if (identifiant == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.organisation.equipe-porte-toujours-son-identifiant-son",
                    "Une équipe porte toujours son identifiant et son établissement.");
        }
        if (codePointDeService == null || codePointDeService.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.organisation.equipe-rattachee-point-service",
                    "Une équipe est rattachée à un point de service.");
        }
        if (libelle == null || libelle.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.organisation.libelle-equipe-obligatoire",
                    "Le libellé de l'équipe est obligatoire.");
        }
        if (membres == null || membres.isEmpty()) {
            throw new RegleMetierViolee(
                    "refus.domaine.organisation.equipe-sans-membre-recevrait-episodes-personne", "Une équipe sans membre recevrait des épisodes que personne ne consulte.");
        }
        return new Equipe(identifiant, etablissement, codePointDeService.trim().toUpperCase(),
                libelle.trim(), membres, true);
    }

    public static Equipe reconstituer(IdentifiantEquipe identifiant,
                                      IdentifiantEtablissement etablissement,
                                      String codePointDeService, String libelle,
                                      Set<String> membres, boolean active) {
        return new Equipe(identifiant, etablissement, codePointDeService, libelle,
                membres == null ? Set.of() : membres, active);
    }

    public void renommer(String nouveauLibelle) {
        if (nouveauLibelle == null || nouveauLibelle.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.organisation.libelle-equipe-obligatoire",
                    "Le libellé de l'équipe est obligatoire.");
        }
        libelle = nouveauLibelle.trim();
    }

    public void ajouterUnMembre(String identifiantUtilisateur) {
        if (identifiantUtilisateur == null || identifiantUtilisateur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.organisation.identifiant-membre-obligatoire",
                    "L'identifiant du membre est obligatoire.");
        }
        membres.add(identifiantUtilisateur.trim());
    }

    public void retirerUnMembre(String identifiantUtilisateur) {
        if (membres.size() == 1 && membres.contains(identifiantUtilisateur)) {
            throw new RegleMetierViolee(
                    "refus.domaine.organisation.retirer-dernier-membre-laisserait-episodes", "Retirer le dernier membre laisserait les épisodes de cette équipe sans personne "
                            + "pour les suivre. Désactivez l'équipe après avoir réattribué ses suivis.");
        }
        membres.remove(identifiantUtilisateur);
    }

    /**
     * Désactive l'équipe. Les épisodes déjà attribués ne sont pas déplacés d'office : les déplacer
     * silencieusement ferait disparaître des usagers de la vue de ceux qui les suivaient.
     */
    public void desactiver() {
        active = false;
    }

    public void reactiver() {
        if (membres.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.organisation.equipe-sans-membre-peut-etre-reactivee",
                    "Une équipe sans membre ne peut pas être réactivée.");
        }
        active = true;
    }

    public IdentifiantEquipe identifiant() {
        return identifiant;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public String codePointDeService() {
        return codePointDeService;
    }

    public String libelle() {
        return libelle;
    }

    public Set<String> membres() {
        return Set.copyOf(membres);
    }

    public boolean estActive() {
        return active;
    }

    public boolean compte(String identifiantUtilisateur) {
        return membres.contains(identifiantUtilisateur);
    }
}
