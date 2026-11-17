package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * Un établissement locataire de la plateforme, et ce qui le distingue des autres.
 *
 * <p>Le cloisonnement existait déjà — chaque donnée porte son établissement, chaque requête le
 * filtre —, mais <strong>le locataire n'existait nulle part comme objet</strong> : c'était une
 * chaîne portée par un en-tête HTTP. Deux conséquences que cet agrégat referme :
 *
 * <ul>
 *   <li>n'importe quel appelant pouvait se déclarer d'un autre établissement et lire ses données.
 *       Le cloisonnement était rigoureux en base et ouvert à la porte ;</li>
 *   <li>aucun inventaire des locataires n'existait : impossible de suspendre l'accès d'un
 *       établissement, ni même de dire lesquels sont raccordés.</li>
 * </ul>
 *
 * <p>Un locataire <strong>suspendu</strong> ne disparaît pas : ses données restent, ses comptes ne
 * s'ouvrent plus. Supprimer un établissement effacerait des dossiers cliniques qu'une obligation de
 * conservation protège.
 */
public final class Locataire {

    private final IdentifiantEtablissement identifiant;
    private final String nom;
    private final String region;
    private final Instant raccordeA;
    private boolean actif;

    private Locataire(IdentifiantEtablissement identifiant, String nom, String region,
                      Instant raccordeA, boolean actif) {
        this.identifiant = identifiant;
        this.nom = nom;
        this.region = region;
        this.raccordeA = raccordeA;
        this.actif = actif;
    }

    public static Locataire raccorder(IdentifiantEtablissement identifiant, String nom,
                                      String region, Instant maintenant) {
        if (identifiant == null) {
            throw new RegleMetierViolee("Un locataire porte toujours son identifiant.");
        }
        if (nom == null || nom.isBlank()) {
            throw new RegleMetierViolee(
                    "Le nom de l'établissement est obligatoire : c'est ce qu'un utilisateur lit "
                            + "pour vérifier qu'il travaille au bon endroit.");
        }
        return new Locataire(identifiant, nom.trim(), region == null ? null : region.trim(),
                maintenant, true);
    }

    public static Locataire reconstituer(IdentifiantEtablissement identifiant, String nom,
                                         String region, Instant raccordeA, boolean actif) {
        return new Locataire(identifiant, nom, region, raccordeA, actif);
    }

    /**
     * Suspend l'accès, sans toucher aux données.
     *
     * <p>Un établissement qui quitte la plateforme cesse d'ouvrir des sessions ; son dossier
     * clinique demeure, parce qu'une obligation de conservation le protège et qu'un retrait
     * définitif se décide ailleurs qu'à l'écran d'administration.
     */
    public void suspendre() {
        actif = false;
    }

    public void reactiver() {
        actif = true;
    }

    public IdentifiantEtablissement identifiant() {
        return identifiant;
    }

    public String nom() {
        return nom;
    }

    public String region() {
        return region;
    }

    public Instant raccordeA() {
        return raccordeA;
    }

    public boolean estActif() {
        return actif;
    }
}
