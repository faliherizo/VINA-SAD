package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.chronologie.LectureDUneRubrique;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.ModificationDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLHistorique;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.usager.ChangementDeChamp;
import ca.vinaitsolution.telesoin.domain.usager.DepotHistoriqueDeLaFiche;
import java.util.List;
import java.util.Set;

/**
 * Les versions de la fiche de l'usager dans l'historique du dossier (critère 3.4 du Devis, ADR-0026,
 * ADR-0042), sous les droits de leur propre lecture ({@link GererLaFicheUsager#historique}) : chaque
 * modification de la fiche ou de l'identité, champ par champ, avant et après, telle qu'elle a été écrite.
 *
 * <p>La fiche n'entre pas dans la chronologie : elle décrit la personne, non ce qui lui est arrivé.
 */
public class FicheAuDossier implements SourceDeLHistorique {

    private static final RubriqueDuDossier RUBRIQUE = RubriqueDuDossier.FICHE_USAGER;

    private final DepotHistoriqueDeLaFiche historique;

    public FicheAuDossier(DepotHistoriqueDeLaFiche historique) {
        this.historique = historique;
    }

    @Override
    public CleDeModule module() {
        return new CleDeModule("usager");
    }

    @Override
    public Set<RubriqueDuDossier> rubriques() {
        return Set.of(RUBRIQUE);
    }

    @Override
    public boolean estLisible(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.estLisible(() -> exigerLaLecture(contexte));
    }

    private static void exigerLaLecture(ContexteAutorisation contexte) {
        contexte.exigerPermission("usager.fiches.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION,
                Role.ROLE_TS_PILOTAGE);
    }

    @Override
    public List<ModificationDuDossier> modifications(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.siLisible(() -> exigerLaLecture(contexte),
                () -> historique.deLUsager(contexte, usager).stream()
                        .map(version -> new ModificationDuDossier(
                                new ElementDeChronologie.Reference(Integer.toString(version.numero()), RUBRIQUE),
                                new ModificationDuDossier.Description("Fiche de l'usager — version " + version.numero(),
                                        version.modification().changements().stream().map(FicheAuDossier::enClair)
                                                .toList()),
                                version.modification().auteur(), version.modification().survenueA()))
                        .toList());
    }

    private static String enClair(ChangementDeChamp changement) {
        return "%s : %s → %s".formatted(changement.libelle(), valeur(changement.avant()), valeur(changement.apres()));
    }

    private static String valeur(String valeur) {
        return valeur == null ? "(vide)" : valeur;
    }
}
