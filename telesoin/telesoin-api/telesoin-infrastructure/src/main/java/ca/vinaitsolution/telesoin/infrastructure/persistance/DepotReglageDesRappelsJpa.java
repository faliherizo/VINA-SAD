package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.DepotReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.communication.ReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Duration;
import java.time.ZoneId;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur du réglage des rappels. */
@Repository
@Transactional
public class DepotReglageDesRappelsJpa implements DepotReglageDesRappels {

    private final Repositories.ReglageDesRappelsRepository repository;

    public DepotReglageDesRappelsJpa(Repositories.ReglageDesRappelsRepository repository) {
        this.repository = repository;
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
        jpa.setFuseau(reglage.fuseau().getId());
        repository.save(jpa);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ReglageDesRappels> reglageDe(ContexteAutorisation contexte) {
        return repository.findById(contexte.etablissement().code())
                .map(DepotReglageDesRappelsJpa::versDomaine);
    }

    private static ReglageDesRappels versDomaine(ReglageDesRappelsJpa jpa) {
        return new ReglageDesRappels(
                new IdentifiantEtablissement(jpa.getEtablissement()),
                jpa.getDebutJournee(),
                jpa.getFinJournee(),
                Duration.ofMinutes(jpa.getAvanceMinutes()),
                Duration.ofMinutes(jpa.getGraceMinutes()),
                ZoneId.of(jpa.getFuseau()));
    }
}
