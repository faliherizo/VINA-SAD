package ca.vinaitsolution.telesoin.domain.parc;

import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.util.List;

/**
 * Familles d'appareils envisagées par la section 9 de l'avis.
 *
 * <p>Chaque famille déclare les paramètres qu'elle produit : c'est ce qui permet de vérifier, à
 * l'attribution, qu'un appareil sert effectivement le protocole de l'usager. Attribuer un glucomètre
 * à un usager suivi pour sa saturation ne provoque pas d'erreur visible — seulement des occurrences
 * jamais satisfaites, découvertes des semaines plus tard.
 *
 * <p>Le tensiomètre figure ici bien qu'absent de la liste préliminaire de l'avis : c'est la
 * recommandation n° 1 du document 8 de la réponse.
 */
public enum FamilleAppareil {

    THERMOMETRE("Thermomètre", List.of(Parametre.TEMPERATURE)),
    BALANCE("Balance", List.of(Parametre.POIDS)),
    OXYMETRE("Oxymètre de pouls", List.of(Parametre.SATURATION_OXYGENE, Parametre.FREQUENCE_CARDIAQUE)),
    GLUCOMETRE("Glucomètre", List.of(Parametre.GLYCEMIE)),
    TENSIOMETRE("Tensiomètre", List.of(Parametre.TENSION_SYSTOLIQUE, Parametre.TENSION_DIASTOLIQUE)),
    PILULIER("Pilulier intelligent", List.of(Parametre.PRISE_MEDICAMENT)),
    DETECTEUR_DE_CHUTE("Détecteur de chute", List.of(Parametre.CHUTE_DETECTEE)),
    CAPTEUR_DE_MOUVEMENT("Capteur de mouvement", List.of(Parametre.ACTIVITE)),
    PASSERELLE("Passerelle cellulaire", List.of());

    private final String libelle;
    private final List<Parametre> parametresProduits;

    FamilleAppareil(String libelle, List<Parametre> parametresProduits) {
        this.libelle = libelle;
        this.parametresProduits = List.copyOf(parametresProduits);
    }

    public String libelle() {
        return libelle;
    }

    public List<Parametre> parametresProduits() {
        return parametresProduits;
    }

    /** Une passerelle ne mesure rien : elle relaie. Elle s'attribue sans protocole correspondant. */
    public boolean estUnRelais() {
        return parametresProduits.isEmpty();
    }
}
