package sound.pezao.backend.service;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import sound.pezao.backend.config.CacheConfig;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import sound.pezao.backend.dto.categoriaDTO.CategoriaMapper;
import sound.pezao.backend.dto.categoriaDTO.CategoriaRequest;
import sound.pezao.backend.dto.categoriaDTO.CategoriaResponse;
import sound.pezao.backend.entities.Categoria;
import sound.pezao.backend.exception.EntityNomeJaExisteException;
import sound.pezao.backend.exception.EntityNotFoundException;
import sound.pezao.backend.repository.CategoriaRepository;

@Service
public class CategoriaService {
    private final CategoriaRepository repository;

    public CategoriaService(CategoriaRepository repository) {
        this.repository = repository;
    }

    @Cacheable(CacheConfig.CATEGORIAS)
    public List<CategoriaResponse> findAll() {
        return CategoriaMapper.toResponse(repository.findAll());
    }


    @PreAuthorize("hasAuthority('CADASTRAR_ITENS')")
    @CacheEvict(cacheNames = CacheConfig.CATEGORIAS, allEntries = true)
    public CategoriaResponse create(CategoriaRequest request){
        if (repository.existsByNomeIgnoreCase(request.nome())) {
            throw new EntityNomeJaExisteException("Categoria", request.nome());
        }
        
        Categoria categoria = CategoriaMapper.toEntity(request);
        return CategoriaMapper.toResponse(repository.save(categoria));  
    }

    @PreAuthorize("hasAuthority('EDITAR_ITENS')")
    @CacheEvict(cacheNames = {CacheConfig.CATEGORIAS, CacheConfig.DASHBOARD}, allEntries = true)
    public CategoriaResponse update(Integer id, CategoriaRequest request){
        Categoria categoria = repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Categoria", id));

        categoria.setNome(request.nome());
        repository.save(categoria);
        return CategoriaMapper.toResponse(categoria);
    }

    @PreAuthorize("hasAuthority('EDITAR_ITENS')")
    @CacheEvict(cacheNames = CacheConfig.CATEGORIAS, allEntries = true)
    public void delete(Integer id){
        if (!repository.existsById(id)) {
            throw new EntityNotFoundException("Categoria", id);
        }
        repository.deleteById(id);
    }
}
