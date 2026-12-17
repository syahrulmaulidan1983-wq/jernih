package wa

import (
	"context"
	"database/sql"
	"errors"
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

func Send(path string, thumb []byte, caption string, video bool, w, h, secs int32) error {
	mu.Lock()
	c := cli
	mu.Unlock()
	if c == nil || c.Store.ID == nil {
		return errors.New("WhatsApp belum tersambung")
	}
	if !c.IsConnected() {
		if err := c.Connect(); err != nil {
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
	var u whatsmeow.UploadResponse
	for try := 0; try < 3; try++ {
		ctx, cancel := context.WithTimeout(bg, 4*time.Minute)
		u, err = c.Upload(ctx, data, kind)
		cancel()
		if err == nil {
			break
		}
		time.Sleep(time.Duration(try+1) * 2 * time.Second)
	}
	if err != nil {
		return err
	}
	data = nil
	stamp := proto.Int64(time.Now().Unix())
	m := &waE2E.Message{}
	if video {
		m.VideoMessage = &waE2E.VideoMessage{URL: &u.URL, DirectPath: &u.DirectPath, MediaKey: u.MediaKey, FileEncSHA256: u.FileEncSHA256, FileSHA256: u.FileSHA256, FileLength: &u.FileLength, Mimetype: proto.String("video/mp4"), Caption: &caption, JPEGThumbnail: thumb, Seconds: proto.Uint32(uint32(secs)), Width: proto.Uint32(uint32(w)), Height: proto.Uint32(uint32(h)), MediaKeyTimestamp: stamp}
	} else {
		m.ImageMessage = &waE2E.ImageMessage{URL: &u.URL, DirectPath: &u.DirectPath, MediaKey: u.MediaKey, FileEncSHA256: u.FileEncSHA256, FileSHA256: u.FileSHA256, FileLength: &u.FileLength, Mimetype: proto.String("image/jpeg"), Caption: &caption, JPEGThumbnail: thumb, Width: proto.Uint32(uint32(w)), Height: proto.Uint32(uint32(h)), MediaKeyTimestamp: stamp}
	}
	ctx, cancel := context.WithTimeout(bg, 90*time.Second)
	defer cancel()
	_, err = c.SendMessage(ctx, types.StatusBroadcastJID, m)
	return err
}
