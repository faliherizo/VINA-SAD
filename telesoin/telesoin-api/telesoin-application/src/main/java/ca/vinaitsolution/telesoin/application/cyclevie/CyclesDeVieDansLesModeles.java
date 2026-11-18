package ca.vinaitsolution.telesoin.application.cyclevie;

import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plateforme.CycleDeModele;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication.Issue;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication.Ligne;
import ca.vinaitsolution.telesoin.domain.plateforme.VoletDeModele;
import java.util.List;

/**
 * Les cycles de vie dans les modèles de paramétrage (DYN-06, DYN-08).
 *
 * <p>La capture ne prend que les cycles que le pilote a lui-même publiés : le cycle par défaut est
 * celui du code, que chaque établissement reçoit déjà, et le propager ne ferait que défaire, à
 * l'alignement, ce que la cible a configuré.
 *
 * <p>L'application <strong>publie</strong> une nouvelle version dans la cible, là où un formulaire
 * reste en brouillon : un cycle de vie n'a pas de brouillon côté serveur, et sa publication ne
 * présente rien à un usager — elle vaut pour les instances ouvertes ensuite, chacune retenant sa
 * version. Le moteur la valide comme toute publication; un refus figure au rapport.
 */
public class CyclesDeVieDansLesModeles implements VoletDeModele<CycleDeModele> {

    static final String CATEGORIE = "cycle de vie";

    private final CyclesDeVie cycles;

    public CyclesDeVieDansLesModeles(CyclesDeVie cycles) {
        this.cycles = cycles;
    }

    @Override
    public List<CycleDeModele> capturer(IdentifiantEtablissement source) {
        return cycles.objets().stream()
                .map(objet -> cycles.enVigueur(source, objet.cle()))
                .filter(CyclesDeVie::estConfiguree)
                .map(version -> new CycleDeModele(version.objet(), version.contenu()))
                .toList();
    }

    /**
     * Une cible qui suit encore le cycle par défaut reçoit celui du modèle; une cible qui a configuré
     * le sien le garde, sauf alignement.
     */
    @Override
    public Ligne appliquer(IdentifiantEtablissement cible, CycleDeModele cycle, Application application) {
        try {
            DefinitionDeCycleDeVie enVigueur = cycles.enVigueur(cible, cycle.objet());
            boolean configuree = CyclesDeVie.estConfiguree(enVigueur);
            if (enVigueur.contenu().equals(cycle.contenu()) || (configuree && !application.aligner())) {
                return new Ligne(CATEGORIE, cycle.objet(), Issue.DEJA_PRESENT, "");
            }
            cycles.publier(cible, cycle.objet(), cycle.contenu(), application.auteur());
            return new Ligne(CATEGORIE, cycle.objet(), configuree ? Issue.ALIGNE : Issue.AJOUTE, "");
        } catch (RegleMetierViolee refus) {
            return new Ligne(CATEGORIE, cycle.objet(), Issue.REFUSE, refus.getMessage());
        }
    }
}
