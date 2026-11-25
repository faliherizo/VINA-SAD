package ca.vinaitsolution.telesoin.application.journal;

import ca.vinaitsolution.telesoin.domain.journal.AncrageDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.ChaineDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncrages;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncragesInjoignable;
import ca.vinaitsolution.telesoin.domain.journal.NatureDAncrage;
import ca.vinaitsolution.telesoin.domain.journal.RegistreDesAncres;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;

/**
 * Devis 16.14 (ADR-0115) — dépose au coffre externe la tête de chaîne de chaque journal, et l'ancre de sa dernière
 * épuration. Non journalisé : consigner le dépôt allongerait le journal qu'il atteste, sans fin.
 */
public class AncrerLeJournal {

    private final CoffreDesAncrages coffre;
    private final ChaineDuJournal chaine;
    private final RegistreDesAncres ancres;
    private final DepotEtablissements etablissements;

    public AncrerLeJournal(CoffreDesAncrages coffre, ChaineDuJournal chaine, RegistreDesAncres ancres,
                           DepotEtablissements etablissements) {
        this.coffre = coffre;
        this.chaine = chaine;
        this.ancres = ancres;
        this.etablissements = etablissements;
    }

    /** Ce que le passage a fait : témoins présents au coffre, établissements dont le dépôt a échoué. */
    public record Bilan(int temoins, int echecs) {
    }

    /** Un établissement dont le dépôt échoue n'empêche pas les autres : il est compté, et repris au passage suivant. */
    public Bilan ancrerPourLOrdonnanceur() {
        if (!coffre.estConfigure()) {
            return new Bilan(0, 0);
        }
        int temoins = 0;
        int echecs = 0;
        for (Etablissement etablissement : etablissements.tous()) {
            try {
                temoins += ancrer(etablissement.identifiant());
            } catch (CoffreDesAncragesInjoignable echec) {
                echecs++;
            }
        }
        return new Bilan(temoins, echecs);
    }

    private int ancrer(IdentifiantEtablissement etablissement) {
        return deposer(etablissement, NatureDAncrage.TETE, chaine.tete(etablissement))
                + deposer(etablissement, NatureDAncrage.EPURATION, ancres.ancre(etablissement));
    }

    private int deposer(IdentifiantEtablissement etablissement, NatureDAncrage nature, TeteDeChaine temoin) {
        if (temoin.rang() == 0) {
            return 0;
        }
        coffre.deposer(new AncrageDuJournal(etablissement, nature, temoin));
        return 1;
    }
}
