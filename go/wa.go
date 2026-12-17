package wa

import (
	"context"
	"database/sql"
	"errors"
	"net/http"
	"os"
	"sync"
	"time"

	"go.mau.fi/whatsmeow"
	"go.mau.fi/whatsmeow/proto/waE2E"
	"go.mau.fi/whatsmeow/store/sqlstore"
	"go.mau.fi/whatsmeow/types"
	"go.mau.fi/whatsmeow/types/events"
	"google.golang.org/protobuf/proto"
	_ "modernc.org/sqlite"
)

type Events interface {
	Code(qr string)
	Ready()
	Note(msg string)
	LoggedOut()
}

var (
	cli *whatsmeow.Client
	ev  Events
	mu  sync.Mutex
	bg  = context.Background()
)

// Start aman dipanggil berulang: bila klien sudah ada, ia tidak dibuat ulang dan sambungan tidak diputus.
func Start(dir string, e Events) error {
	mu.Lock()
	defer mu.Unlock()
	ev = e
	if cli != nil {
		if cli.Store.ID != nil {
			if !cli.IsConnected() {
				if err := cli.Connect(); err != nil {
					return err
				}
			}
			if cli.IsLoggedIn() {
				e.Ready()
			}
			return nil
		}
		e.Code("belum-tertaut")
		return nil
	}
	db, err := sql.Open("sqlite", "file:"+dir+"/wa.db?_pragma=foreign_keys(1)&_pragma=busy_timeout(10000)")
	if err != nil {
		return err
	}
	c := sqlstore.NewWithDB(db, "sqlite3", nil)
	if err = c.Upgrade(bg); err != nil {
		return err
	}
	dev, err := c.GetFirstDevice(bg)
	if err != nil {
		return err
	}
	cli = whatsmeow.NewClient(dev, nil)
	cli.AddEventHandler(func(v any) {
		mu.Lock()
		cur := ev
		mu.Unlock()
		if cur == nil {
			return
		}
		switch v.(type) {
		case *events.Connected:
			cur.Ready()
		case *events.LoggedOut:
			go func() {
				mu.Lock()
				cli = nil
				mu.Unlock()
				cur.LoggedOut()
			}()
		}
	})
	if cli.Store.ID == nil {
		ch, err := cli.GetQRChannel(bg)
		if err != nil {
			return err
		}
		go func() {
			for i := range ch {
				if i.Event == "code" {
					mu.Lock()
					cur := ev
					mu.Unlock()
					if cur != nil {
						cur.Code(i.Code)
					}
				}
			}
		}()
	}
	return cli.Connect()
}

// Pastikan menyambungkan kembali klien yang sudah tertaut bila sambungannya terputus.
func Pastikan() {
	mu.Lock()
	defer mu.Unlock()
	if cli != nil && cli.Store.ID != nil && !cli.IsConnected() {
		_ = cli.Connect()
	}
}

func segarkan(c *whatsmeow.Client) error {
	c.Disconnect()
	ch, err := c.GetQRChannel(bg)
	if err != nil {
		return err
	}
	go func() {
		for range ch {
		}
	}()
	if err := c.Connect(); err != nil {
		return err
	}
	time.Sleep(1500 * time.Millisecond)
	return nil
}

func Pair(phone string) (string, error) {
	mu.Lock()
	c := cli
	mu.Unlock()
	if c == nil {
		return "", errors.New("klien belum siap")
	}
	if !c.IsConnected() {
		if err := segarkan(c); err != nil {
			return "", err
		}
	}
	return c.PairPhone(bg, phone, true, whatsmeow.PairClientChrome, "Chrome (Linux)")
}

// Progres menerima laporan tahap pengiriman (0 sampai 100) untuk ditampilkan di aplikasi.
type Progres interface {
	Tahap(persen int32, teks string)
}

func Send(path string, thumb []byte, caption string, video bool, w, h, secs int32, p Progres) error {
	lapor := func(n int32, t string) {
		if p != nil {
			p.Tahap(n, t)
		}
	}
	mu.Lock()
	c := cli
	mu.Unlock()
	if c == nil || c.Store.ID == nil {
		return errors.New("WhatsApp belum tersambung")
	}
	lapor(2, "Menyambungkan ke WhatsApp...")
	if !c.IsConnected() {
		if err := c.Connect(); err != nil && !errors.Is(err, whatsmeow.ErrAlreadyConnected) {
			return err
		}
	}
	for i := 0; i < 24 && !c.IsLoggedIn(); i++ {
		time.Sleep(500 * time.Millisecond)
	}
	if !c.IsLoggedIn() {
		return errors.New("WhatsApp belum tersambung")
	}
	data, err := os.ReadFile(path)
	if err != nil {
		return err
	}
	kind := whatsmeow.MediaImage
	if video {
		kind = whatsmeow.MediaVideo
	}
	m := &waE2E.Message{}
	var verr error
	for try := 0; try < 3; try++ {
		lapor(5, "Mengunggah ke WhatsApp...")
		ctx, cancel := context.WithTimeout(bg, 4*time.Minute)
		u, err := c.Upload(ctx, data, kind)
		cancel()
		if err != nil {
			verr = err
			time.Sleep(time.Duration(try+1) * 2 * time.Second)
			if !c.IsConnected() {
				_ = c.Connect()
			}
			continue
		}
		lapor(75, "Memeriksa unggahan...")
		if video {
			m.VideoMessage = &waE2E.VideoMessage{URL: &u.URL, DirectPath: &u.DirectPath, MediaKey: u.MediaKey, FileEncSHA256: u.FileEncSHA256, FileSHA256: u.FileSHA256, FileLength: &u.FileLength, Mimetype: proto.String("video/mp4"), MediaKeyTimestamp: proto.Int64(time.Now().Unix()), Caption: &caption, JPEGThumbnail: thumb, Seconds: proto.Uint32(uint32(secs)), Width: proto.Uint32(uint32(w)), Height: proto.Uint32(uint32(h))}
		} else {
			m.ImageMessage = &waE2E.ImageMessage{URL: &u.URL, DirectPath: &u.DirectPath, MediaKey: u.MediaKey, FileEncSHA256: u.FileEncSHA256, FileSHA256: u.FileSHA256, FileLength: &u.FileLength, Mimetype: proto.String("image/jpeg"), MediaKeyTimestamp: proto.Int64(time.Now().Unix()), Caption: &caption, JPEGThumbnail: thumb, Width: proto.Uint32(uint32(w)), Height: proto.Uint32(uint32(h))}
		}
		// Cek ringan (1 byte) bahwa file ada di server, tanpa mengunduh ulang seluruhnya.
		if err = adaDiServer(u.URL); err != nil {
			verr = errors.New("unggahan tidak bisa diverifikasi: " + err.Error())
			time.Sleep(time.Duration(try+1) * 2 * time.Second)
			continue
		}
		verr = nil
		break
	}
	if verr != nil {
		return verr
	}
	data = nil
	lapor(92, "Mengirim ke Status...")
	ctx, cancel := context.WithTimeout(bg, 90*time.Second)
	defer cancel()
	if _, err = c.SendMessage(ctx, types.StatusBroadcastJID, m); err != nil {
		return err
	}
	lapor(100, "Selesai")
	return nil
}

// adaDiServer hanya gagal bila server jelas menyatakan file tidak ada.
func adaDiServer(url string) error {
	ctx, cancel := context.WithTimeout(bg, 15*time.Second)
	defer cancel()
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, url, nil)
	if err != nil {
		return nil
	}
	req.Header.Set("Origin", "https://web.whatsapp.com")
	req.Header.Set("Referer", "https://web.whatsapp.com/")
	req.Header.Set("Range", "bytes=0-0")
	res, err := http.DefaultClient.Do(req)
	if err != nil {
		return nil
	}
	res.Body.Close()
	if res.StatusCode == http.StatusNotFound || res.StatusCode == http.StatusGone {
		return errors.New("file tidak ditemukan di server")
	}
	return nil
}
