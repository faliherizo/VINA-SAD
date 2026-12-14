package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.EpurateurDuJournal;
import ca.vinaitsolution.telesoin.domain.conservation.EpurationApprouvee;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.journal.RegistreDesAncres;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.conservation.AnnonceDeLEpurationJdbc;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Épure le début du journal d'utilisation d'un établissement et en tient les ancres (Devis 16.14, ADR-0013, ADR-0036),
 * en JPQL portable (US-609-h13, ADR-0267).
 *
 * <p>Tout se fait en une transaction : le rang retenu est celui qui précède la première entrée scellée postérieure au
 * seuil — tout ce qui est retiré forme donc le début de la chaîne —, l'ancre (ce rang, l'empreinte de son entrée) est
 * inscrite d'abord, la transaction s'annonce à la base ({@link AnnonceDeLEpurationJdbc}, seule part écrite dans la
 * langue du SGBD), puis les entrées sont retirées par une instruction JPQL. La base vérifie elle-même ce qu'elle ouvre
 * (Liquibase 082, 305) : l'ancre de cette transaction, une épuration approuvée non encore exécutée, des entrées
 * antérieures au seuil et de rang au plus celui de l'ancre. Le premier rang retenu par un gel se lit dans la même
 * transaction ({@link RetenueDuJournalRepository}).
 */
@Component
public class EpurateurDuJournalJpa implements EpurateurDuJournal, RegistreDesAncres {

    private final EpurationDuJournalRepository journal;
    private final AncresDuJournalRepository ancres;
    private final RetenueDuJournalRepository retenue;
    private final AnnonceDeLEpurationJdbc annonce;
    private final TransactionTemplate transaction;
    private final Clock horloge;

    /*
     * Six paramètres, au-delà du seuil de quatre : des collaborateurs injectés par Spring, chacun d'une nature distincte
     * (lectures et suppression du journal, ancres, gels, annonce à la base, transactions, horloge); les grouper ne
     * créerait qu'un sac sans comportement.
     */
    @SuppressWarnings("java:S107")
    public EpurateurDuJournalJpa(EpurationDuJournalRepository journal, AncresDuJournalRepository ancres,
                                 RetenueDuJournalRepository retenue, AnnonceDeLEpurationJdbc annonce,
                                 PlatformTransactionManager transactions, Clock horloge) {
        this.journal = journal;
        this.ancres = ancres;
        this.retenue = retenue;
        this.annonce = annonce;
        this.transaction = new TransactionTemplate(transactions);
        this.horloge = horloge;
    }

    @Override
    @Transactional(readOnly = true)
    public TeteDeChaine ancre(IdentifiantEtablissement etablissement) {
        return ancres.findFirstByEtablissementOrderByRangDescPoseeADesc(etablissement.code())
                .map(AncreDuJournalJpa::versDomaine).orElseGet(TeteDeChaine::origine);
    }

    @Override
    public EpurationDuJournal epurer(EpurationApprouvee approbation, Instant avant, Set<UUID> geles) {
        return transaction.execute(etat -> epurerDansLaTransaction(approbation, avant, geles));
    }

    private EpurationDuJournal epurerDansLaTransaction(EpurationApprouvee approbation, Instant avant,
                                                       Set<UUID> geles) {
        String etablissement = approbation.etablissement().code();
        TeteDeChaine precedente = ancre(approbation.etablissement());
        long rang = Math.max(precedente.rang(), Math.min(dernierRangAnterieur(etablissement, avant),
                retenue.premierRang(etablissement, geles) - 1));
        TeteDeChaine nouvelle = rang == precedente.rang() ? precedente
                : new TeteDeChaine(rang, new Empreinte(journal.empreinteAuRang(etablissement, rang)));
        long visees = journal.compterLesVisees(etablissement, avant, rang, geles);
        UUID identifiant = UUID.randomUUID();
        ancres.saveAndFlush(AncreDuJournalJpa.de(new AncreDuJournalJpa.Pose(identifiant, etablissement,
                approbation.proposition().consignation().identifiant(), avant, horloge.instant()), nouvelle, visees));
        annonce.annoncer(identifiant);
        int retirees = journal.deleteLesVisees(etablissement, avant, rang, geles);
        annonce.retirer();
        return new EpurationDuJournal(retirees, nouvelle);
    }

    /**
     * Le rang qui précède la première entrée scellée au seuil ou après : tout rang jusqu'à lui est antérieur au seuil.
     * Sans entrée récente, le dernier rang scellé; sans entrée scellée, zéro.
     */
    private long dernierRangAnterieur(String etablissement, Instant seuil) {
        long premierRecent = journal.premierRangRecent(etablissement, seuil);
        return premierRecent > 0 ? premierRecent - 1 : journal.dernierRangScelle(etablissement);
    }
}
