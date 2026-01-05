/**
 * PGDocGen HTML Documentation - Main JavaScript
 * Provides search, navigation, and theme switching functionality
 */

(function() {
    'use strict';

    // Theme management
    const ThemeManager = {
        init: function() {
            // Check for saved theme preference or default to light
            const savedTheme = localStorage.getItem('pgdocgen-theme') || 'light';
            this.setTheme(savedTheme);
            
            // Setup theme toggle button
            const themeToggle = document.getElementById('theme-toggle');
            if (themeToggle) {
                themeToggle.addEventListener('click', () => {
                    const currentTheme = document.body.classList.contains('dark-theme') ? 'dark' : 'light';
                    const newTheme = currentTheme === 'light' ? 'dark' : 'light';
                    this.setTheme(newTheme);
                });
            }
        },
        
        setTheme: function(theme) {
            if (theme === 'dark') {
                document.body.classList.add('dark-theme');
                document.body.classList.remove('light-theme');
            } else {
                document.body.classList.add('light-theme');
                document.body.classList.remove('dark-theme');
            }
            localStorage.setItem('pgdocgen-theme', theme);
            
            // Update toggle button icon
            const themeToggle = document.getElementById('theme-toggle');
            if (themeToggle) {
                themeToggle.innerHTML = theme === 'dark' 
                    ? '☀️' 
                    : '🌙';
                themeToggle.setAttribute('title', `Switch to ${theme === 'dark' ? 'light' : 'dark'} theme`);
            }
        }
    };

    // Search functionality
    const SearchManager = {
        searchIndex: null,
        searchInput: null,
        searchResults: null,
        searchOverlay: null,
        
        init: function() {
            this.searchInput = document.getElementById('search-input');
            this.searchResults = document.getElementById('search-results');
            this.searchOverlay = document.getElementById('search-overlay');
            
            if (!this.searchInput) return;
            
            // Build search index on page load
            this.buildSearchIndex();
            
            // Setup search input event listeners
            this.searchInput.addEventListener('input', (e) => {
                this.performSearch(e.target.value);
            });
            
            this.searchInput.addEventListener('focus', () => {
                if (this.searchInput.value) {
                    this.showResults();
                }
            });
            
            // Keyboard shortcuts
            document.addEventListener('keydown', (e) => {
                // Ctrl+K or Cmd+K to focus search
                if ((e.ctrlKey || e.metaKey) && e.key === 'k') {
                    e.preventDefault();
                    this.searchInput.focus();
                }
                
                // Escape to close search
                if (e.key === 'Escape' && document.activeElement === this.searchInput) {
                    this.hideResults();
                    this.searchInput.blur();
                }
            });
            
            // Close search when clicking outside
            document.addEventListener('click', (e) => {
                if (!this.searchInput.contains(e.target) && 
                    !this.searchResults.contains(e.target)) {
                    this.hideResults();
                }
            });
        },
        
        buildSearchIndex: function() {
            this.searchIndex = [];
            
            // Index all links and headings
            const links = document.querySelectorAll('a[href]');
            links.forEach(link => {
                const text = link.textContent.trim();
                const href = link.getAttribute('href');
                if (text && href && !href.startsWith('#')) {
                    this.searchIndex.push({
                        text: text,
                        href: href,
                        type: 'link'
                    });
                }
            });
            
            // Index all headings
            const headings = document.querySelectorAll('h1, h2, h3, h4, h5, h6');
            headings.forEach(heading => {
                const text = heading.textContent.trim();
                const id = heading.id || heading.textContent.toLowerCase().replace(/\s+/g, '-');
                if (text) {
                    this.searchIndex.push({
                        text: text,
                        href: `#${id}`,
                        type: 'heading',
                        element: heading
                    });
                }
            });
            
            // Index table names and schema names
            const schemaItems = document.querySelectorAll('.schema-item, .table-card');
            schemaItems.forEach(item => {
                const link = item.querySelector('a');
                if (link) {
                    const text = link.textContent.trim();
                    const href = link.getAttribute('href');
                    if (text && href) {
                        this.searchIndex.push({
                            text: text,
                            href: href,
                            type: 'object'
                        });
                    }
                }
            });
        },
        
        performSearch: function(query) {
            if (!query || query.length < 2) {
                this.hideResults();
                return;
            }
            
            const lowerQuery = query.toLowerCase();
            const results = this.searchIndex
                .filter(item => item.text.toLowerCase().includes(lowerQuery))
                .slice(0, 10); // Limit to 10 results
            
            this.displayResults(results, query);
        },
        
        displayResults: function(results, query) {
            if (results.length === 0) {
                this.searchResults.innerHTML = '<div class="search-result-item">No results found</div>';
                this.showResults();
                return;
            }
            
            this.searchResults.innerHTML = results.map(item => {
                const highlightedText = this.highlightMatch(item.text, query);
                return `
                    <a href="${item.href}" class="search-result-item">
                        <div class="search-result-title">${highlightedText}</div>
                        <div class="search-result-type">${item.type}</div>
                    </a>
                `;
            }).join('');
            
            this.showResults();
        },
        
        highlightMatch: function(text, query) {
            const regex = new RegExp(`(${query})`, 'gi');
            return text.replace(regex, '<mark>$1</mark>');
        },
        
        showResults: function() {
            if (this.searchResults && this.searchOverlay) {
                this.searchResults.style.display = 'block';
                this.searchOverlay.style.display = 'block';
            }
        },
        
        hideResults: function() {
            if (this.searchResults && this.searchOverlay) {
                this.searchResults.style.display = 'none';
                this.searchOverlay.style.display = 'none';
            }
        }
    };

    // Navigation functionality
    const NavigationManager = {
        init: function() {
            // Smooth scroll for anchor links
            document.querySelectorAll('a[href^="#"]').forEach(anchor => {
                anchor.addEventListener('click', function(e) {
                    const href = this.getAttribute('href');
                    if (href !== '#' && href.length > 1) {
                        const target = document.querySelector(href);
                        if (target) {
                            e.preventDefault();
                            target.scrollIntoView({
                                behavior: 'smooth',
                                block: 'start'
                            });
                        }
                    }
                });
            });
            
            // Highlight current section in navigation
            this.highlightCurrentSection();
            
            // Setup back to top button
            this.setupBackToTop();
        },
        
        highlightCurrentSection: function() {
            const sections = document.querySelectorAll('h1, h2, h3');
            const observer = new IntersectionObserver((entries) => {
                entries.forEach(entry => {
                    if (entry.isIntersecting) {
                        // Remove previous active class
                        document.querySelectorAll('.nav-active').forEach(el => {
                            el.classList.remove('nav-active');
                        });
                        
                        // Add active class to current section
                        const id = entry.target.id || entry.target.textContent.toLowerCase().replace(/\s+/g, '-');
                        const navLink = document.querySelector(`a[href="#${id}"]`);
                        if (navLink) {
                            navLink.classList.add('nav-active');
                        }
                    }
                });
            }, {
                rootMargin: '-20% 0px -70% 0px'
            });
            
            sections.forEach(section => {
                observer.observe(section);
            });
        },
        
        setupBackToTop: function() {
            // Create back to top button
            const backToTop = document.createElement('button');
            backToTop.id = 'back-to-top';
            backToTop.innerHTML = '↑';
            backToTop.setAttribute('aria-label', 'Back to top');
            backToTop.style.cssText = `
                position: fixed;
                bottom: 20px;
                right: 20px;
                width: 40px;
                height: 40px;
                border-radius: 50%;
                background: #667eea;
                color: white;
                border: none;
                cursor: pointer;
                display: none;
                z-index: 1000;
                box-shadow: 0 2px 8px rgba(0,0,0,0.2);
                font-size: 20px;
                transition: all 0.3s;
            `;
            
            document.body.appendChild(backToTop);
            
            // Show/hide button based on scroll position
            window.addEventListener('scroll', () => {
                if (window.pageYOffset > 300) {
                    backToTop.style.display = 'block';
                } else {
                    backToTop.style.display = 'none';
                }
            });
            
            // Scroll to top on click
            backToTop.addEventListener('click', () => {
                window.scrollTo({
                    top: 0,
                    behavior: 'smooth'
                });
            });
        }
    };

    // Initialize when DOM is ready
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', () => {
            ThemeManager.init();
            SearchManager.init();
            NavigationManager.init();
        });
    } else {
        ThemeManager.init();
        SearchManager.init();
        NavigationManager.init();
    }
})();

