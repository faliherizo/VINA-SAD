package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.DepotReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.communication.ReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Duration;
import java.time.ZoneId;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur du réglage des rappels.
 *
 * <p>Un fuseau absent ({@code NULL}) signifie « celui de l'établissement » (DYN-05) : il se relit au
 * calendrier de l'établissement à chaque lecture, de sorte qu'un changement de fuseau de
 * l'établissement s'applique aux rappels sans réenregistrer leur horaire.
 */
@Repository
@Transactional
public class DepotReglageDesRappelsJpa implements DepotReglageDesRappels {

    private final Repositories.ReglageDesRappelsRepository repository;
    private final CalendrierDesEtablissements calendrier;

    public DepotReglageDesRappelsJpa(Repositories.ReglageDesRappelsRepository repository,
                                     CalendrierDesEtablissements calendrier) {
        this.repository = repository;
        this.calendrier = calendrier;
    }

    @Override
    public void enregistrer(ReglageDesRappels reglage) {
        ReglageDesRappelsJpa jpa = repository.findById(reglage.etablissement().code())
                .orElseGet(ReglageDesRappelsJpa::new);
        jpa.setEtablissement(reglage.etablissement().code());
        jpa.setDebutJournee(reglage.debutDeLaJournee());
        jpa.setFinJournee(reglage.finDeLaJournee());
        jpa.setAvanceMinutes((int) reglage.avance().toMinutes());
        jpa.setGraceMinutes((int) reglage.grace().toMinutes());
        jpa.setFuseau(reglage.fuseauImpose() ? reglage.fuseau().getId() : null);
        repository.save(jpa);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ReglageDesRappels> reglageDe(ContexteAutorisation contexte) {
        return repository.findById(contexte.etablissement().code())
                .map(this::versDomaine);
    }

    private ReglageDesRappels versDomaine(ReglageDesRappelsJpa jpa) {
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(jpa.getEtablissement());
        boolean impose = jpa.getFuseau() != null;
        return new ReglageDesRappels(
                etablissement,
                jpa.getDebutJournee(),
                jpa.getFinJournee(),
                Duration.ofMinutes(jpa.getAvanceMinutes()),
                Duration.ofMinutes(jpa.getGraceMinutes()),
                impose ? ZoneId.of(jpa.getFuseau()) : calendrier.horlogeDe(etablissement).getZone(),
                impose);
    }
}
