package com.tribunaltrack.compensation.infra.persistence;
import java.time.LocalDate; import java.util.*; import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param;
interface CompensationJpaRepository extends JpaRepository<CompensationJpaEntity,Long>{Optional<CompensationJpaEntity> findByCaseIdAndVictimPersonId(Long c,Long v);List<CompensationJpaEntity> findByCaseId(Long c);}
interface AwardJpaRepository extends JpaRepository<AwardJpaEntity,Long>{Optional<AwardJpaEntity> findByCaseId(Long c);}
interface DepositJpaRepository extends JpaRepository<AwardDepositJpaEntity,Long>{Optional<AwardDepositJpaEntity> findByAwardId(Long id);}
interface AllocationJpaRepository extends JpaRepository<AllocationJpaEntity,Long>{List<AllocationJpaEntity> findByAwardId(Long id);}
interface MacadJpaRepository extends JpaRepository<MacadJpaEntity,Long>{Optional<MacadJpaEntity> findByAwardId(Long id);}
interface AwardRegisterJpaRepository extends JpaRepository<AwardRegisterJpaEntity,Long>{@Query("select e from AwardRegisterJpaEntity e where e.entryDate between :from and :to order by e.entryDate")List<AwardRegisterJpaEntity> findBetween(@Param("from") LocalDate from,@Param("to") LocalDate to);}
