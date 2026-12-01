package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotMilieuxDeVie;
import ca.vinaitsolution.telesoin.domain.usager.HistoriqueDesMilieuxDeVie;
import ca.vinaitsolution.telesoin.domain.usager.MilieuDeVie;
import ca.vinaitsolution.telesoin.domain.usager.MilieuxDeVieEnVigueur;
import ca.vinaitsolution.telesoin.domain.usager.RessourcesDesMilieuxDeVie;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Le port {@link MilieuxDeVieEnVigueur} (ADR-0172) implanté sur les milieux de vie déclarés au dossier : la
 * planification y lit, au jour d'une intervention, le milieu où vit l'usager et son adresse, sans lire aucune table du
 * module « usager ». Ni permission ni journal ici : c'est la planification qui exige ses droits sur l'usager et
 * journalise sa lecture.
 */
public class MilieuxDeVieEnVigueurDeLaFiche implements MilieuxDeVieEnVigueur {

    private final DepotMilieuxDeVie milieux;
    private final RessourcesDesMilieuxDeVie ressources;
    private final ConsulterLesReferentiels referentiels;

    public MilieuxDeVieEnVigueurDeLaFiche(DepotMilieuxDeVie milieux, RessourcesDesMilieuxDeVie ressources,
                                          ConsulterLesReferentiels referentiels) {
        this.milieux = milieux;
        this.ressources = ressources;
        this.referentiels = referentiels;
    }

    @Override
    public Optional<LieuDeVie> le(ContexteAutorisation contexte, IdentifiantUsager usager, LocalDate jour) {
        Optional<MilieuDeVie> enVigueur = HistoriqueDesMilieuxDeVie.de(milieux.deLUsager(contexte, usager))
                .enVigueurLe(jour);
        if (enVigueur.isEmpty()) {
            return Optional.empty();
        }
        MilieuDeVie milieu = enVigueur.get();
        return Optional.of(new LieuDeVie(MilieuxEnClair.pour(contexte, referentiels, ressources).decrire(milieu).milieu(),
                milieu.lieu().adresse(), milieu.depuis()));
    }
}
