package com.example.adela.controllers;

import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.adela.dto.EstudianteCrearDTO;
import com.example.adela.dto.EstudianteDTO;
import com.example.adela.entities.Estudiante;
import com.example.adela.entities.UsuarioEstado;
import com.example.adela.repositories.EstudianteRepository;
import com.example.adela.security.JwtUtil;

@RestController
@RequestMapping("/ms-auth/estudiantes")
public class EstudianteController {
	
    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private EstudianteRepository estudianteRepository;
        
    @GetMapping
    @PreAuthorize("hasRole('PROFESOR') or hasRole('ADMINISTRADOR')")
    public ResponseEntity<List<Estudiante>> listarEstudiantes() {
        return ResponseEntity.ok(estudianteRepository.findAll());
    }
    
    @GetMapping("/{email}")
    @PreAuthorize("hasRole('ADMINISTRADOR') or hasRole('PROFESOR') or hasRole('ESTUDIANTE')")
    public ResponseEntity<?> consultarPorCorreo(@PathVariable String email) {
        
        Optional<Estudiante> estudianteOptional = estudianteRepository.findById(email);
        if (!estudianteOptional.isPresent()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Estudiante no encontrado con el correo: " + email);
        }
        
        return ResponseEntity.ok(estudianteOptional.get());
    }
    
    @PostMapping("/create")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<?> crearCascaras(@RequestBody List<EstudianteCrearDTO> estudiantesDto) {
        List<Estudiante> resultado = new LinkedList<>();

        for (EstudianteCrearDTO dto : estudiantesDto) {
            Optional<Estudiante> existenteOpt = estudianteRepository.findByEmail(dto.getEmail());

            Estudiante estudiante;
            if (existenteOpt.isPresent()) {
                estudiante = existenteOpt.get();
            } else {
                estudiante = new Estudiante();
                estudiante.setEmail(dto.getEmail());
                estudiante.setNombre(dto.getNombre());
                estudiante.setEstado(UsuarioEstado.INCOMPLETA);
                estudiante = estudianteRepository.save(estudiante);
            }

            resultado.add(estudiante);
        }

        List<EstudianteDTO> dtos = resultado.stream()
                .map(EstudianteDTO::from)
                .toList();

        return ResponseEntity.ok(dtos);
    }

    @PutMapping
    @PreAuthorize("hasRole('ESTUDIANTE') or hasRole('ESTUDIANTE_INCOMPLETO')")
    public ResponseEntity<?> actualizarEstudiante(@RequestBody EstudianteDTO estudianteDTO) {
        Estudiante estud = (Estudiante) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        
        String email = estud.getEmail();

        List<String> errores = new LinkedList<String>();
        if (estudianteDTO.getCodigo() == null) {
            errores.add("codigo");
        }
        if (estudianteDTO.getFechaNacimiento() == null) {
            errores.add("fecha de nacimiento");
        }
        if (estudianteDTO.getGenero() == null) {
            errores.add("genero");
        }
        if (errores.size() > 0) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body("Estudiante presenta errores en los siguientes campos: " + errores.toString());
        }
        
        Optional<Estudiante> estudianteOptional = estudianteRepository.findById(email);
        if (!estudianteOptional.isPresent()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Estudiante no encontrado con el correo: " + email);
        }
        
        Estudiante estudianteExistente = estudianteOptional.get();
        
        // Verificar si el usuario estaba incompleto ANTES de actualizar
        boolean eraIncompleto = estudianteExistente.getEstado() == UsuarioEstado.INCOMPLETA;
        
        // Actualizar datos
        estudianteExistente.setCodigo(estudianteDTO.getCodigo());
        estudianteExistente.setGenero(estudianteDTO.getGenero());
        estudianteExistente.setFecha_nacimiento(estudianteDTO.getFechaNacimiento());
        estudianteExistente.setEstado(UsuarioEstado.ACTIVA);
        
        Estudiante estudianteActualizado = estudianteRepository.save(estudianteExistente);
        
        // Si era incompleto, generar nuevo token
        if (eraIncompleto) {
            String nuevoToken = jwtUtil.generateToken(estudianteActualizado);
            
            Map<String, Object> response = new HashMap<>();
            response.put("estudiante", estudianteActualizado);
            response.put("token", nuevoToken);
            response.put("requiereReautenticacion", true);
            
            return ResponseEntity.ok(response);
        }
        
        // Si ya era completo, solo devolver el estudiante
        return ResponseEntity.ok(estudianteActualizado);
    }
    
}